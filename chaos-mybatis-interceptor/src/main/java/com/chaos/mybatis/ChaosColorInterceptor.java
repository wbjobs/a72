package com.chaos.mybatis;

import com.chaos.common.trace.TraceContext;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.SqlCommandType;
import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.plugin.Intercepts;
import org.apache.ibatis.plugin.Invocation;
import org.apache.ibatis.plugin.Signature;
import org.apache.ibatis.session.ResultHandler;
import org.apache.ibatis.session.RowBounds;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Properties;

@Intercepts({
        @Signature(type = Executor.class, method = "update", args = {MappedStatement.class, Object.class}),
        @Signature(type = Executor.class, method = "query", args = {MappedStatement.class, Object.class,
                RowBounds.class, ResultHandler.class})
})
public class ChaosColorInterceptor implements Interceptor {

    private static final Logger log = LoggerFactory.getLogger(ChaosColorInterceptor.class);

    private static final String CHAOS_COLOR_COLUMN = "chaos_color";

    @Override
    public Object intercept(Invocation invocation) throws Throwable {
        MappedStatement mappedStatement = (MappedStatement) invocation.getArgs()[0];
        Object parameter = invocation.getArgs()[1];

        String chaosColor = TraceContext.getChaosColor();
        String traceId = TraceContext.getTraceId();

        if (chaosColor == null) {
            return invocation.proceed();
        }

        BoundSql boundSql = mappedStatement.getBoundSql(parameter);
        String originalSql = boundSql.getSql();
        SqlCommandType commandType = mappedStatement.getSqlCommandType();

        String modifiedSql;
        if (commandType == SqlCommandType.INSERT) {
            modifiedSql = modifyInsertSql(originalSql, chaosColor);
        } else if (commandType == SqlCommandType.UPDATE) {
            modifiedSql = modifyUpdateSql(originalSql, chaosColor);
        } else if (commandType == SqlCommandType.DELETE) {
            modifiedSql = modifyDeleteSql(originalSql, chaosColor);
        } else if (commandType == SqlCommandType.SELECT) {
            modifiedSql = modifySelectSql(originalSql, chaosColor);
        } else {
            modifiedSql = addColorComment(originalSql, chaosColor);
        }

        log.debug("SQL modified - traceId: {}, color: {}, type: {}", traceId, chaosColor, commandType);
        log.debug("Original SQL: {}", originalSql);
        log.debug("Modified SQL: {}", modifiedSql);

        Field field = boundSql.getClass().getDeclaredField("sql");
        field.setAccessible(true);
        field.set(boundSql, modifiedSql);

        Object result = invocation.proceed();

        recordOperation(commandType, mappedStatement, result, chaosColor);

        return result;
    }

    private String modifyInsertSql(String sql, String chaosColor) {
        String lowerSql = sql.toLowerCase();
        int valuesIndex = lowerSql.indexOf("values");

        if (valuesIndex == -1) {
            return addColorComment(sql, chaosColor);
        }

        int colorColIndex = lowerSql.indexOf(CHAOS_COLOR_COLUMN);
        if (colorColIndex != -1 && colorColIndex < valuesIndex) {
            return addColorComment(sql, chaosColor);
        }

        String beforeValues = sql.substring(0, valuesIndex);
        int openParen = beforeValues.lastIndexOf("(");
        int closeParen = beforeValues.lastIndexOf(")");

        if (openParen != -1 && closeParen != -1) {
            String columnsPart = sql.substring(openParen + 1, closeParen);
            String valuesPart = sql.substring(valuesIndex);

            String newColumns = columnsPart + ", " + CHAOS_COLOR_COLUMN;

            int valuesOpenParen = valuesPart.indexOf("(");
            int valuesCloseParen = valuesPart.lastIndexOf(")");

            if (valuesOpenParen != -1 && valuesCloseParen != -1) {
                String innerValues = valuesPart.substring(valuesOpenParen + 1, valuesCloseParen);
                String remaining = valuesPart.substring(valuesCloseParen + 1);

                String newValue = innerValues + ", '" + chaosColor + "'";

                String result = sql.substring(0, openParen + 1) + newColumns + ")" +
                        sql.substring(closeParen, valuesIndex + valuesOpenParen + 1) +
                        newValue + ")" + remaining;

                return addColorComment(result, chaosColor);
            }
        }

        return addColorComment(sql, chaosColor);
    }

    private String modifyUpdateSql(String sql, String chaosColor) {
        String lowerSql = sql.toLowerCase();
        int setIndex = lowerSql.indexOf("set");

        if (setIndex == -1) {
            return addColorComment(sql, chaosColor);
        }

        if (lowerSql.contains(CHAOS_COLOR_COLUMN)) {
            return addColorComment(sql, chaosColor);
        }

        int whereIndex = lowerSql.indexOf("where", setIndex);

        if (whereIndex == -1) {
            whereIndex = sql.length();
        }

        StringBuilder result = new StringBuilder(sql);

        String setPart = sql.substring(setIndex + 3, whereIndex);

        if (!setPart.trim().endsWith(",")) {
            result.insert(whereIndex, " " + CHAOS_COLOR_COLUMN + " = '" + chaosColor + "' ");
        } else {
            result.insert(whereIndex, ", " + CHAOS_COLOR_COLUMN + " = '" + chaosColor + "' ");
        }

        return addColorComment(result.toString(), chaosColor);
    }

    private String modifyDeleteSql(String sql, String chaosColor) {
        return addColorComment(sql, chaosColor);
    }

    private String modifySelectSql(String sql, String chaosColor) {
        return addColorComment(sql, chaosColor);
    }

    private String addColorComment(String sql, String chaosColor) {
        return sql + " /* CHAOS_COLOR: " + chaosColor + " */";
    }

    @SuppressWarnings("unchecked")
    private void recordOperation(SqlCommandType commandType, MappedStatement mappedStatement,
                                Object result, String chaosColor) {
        try {
            String tableName = extractTableName(mappedStatement.getId());
            String operation = commandType.name();

            if (commandType == SqlCommandType.SELECT && result instanceof List) {
                List<?> list = (List<?>) result;
                for (Object row : list) {
                    Object id = extractId(row);
                    if (id != null) {
                        TraceContext.recordDatabaseOperation(tableName, operation, id);
                    }
                }
            } else if (commandType == SqlCommandType.INSERT && result instanceof Number) {
                Number num = (Number) result;
                int affectedRows = num.intValue();
                TraceContext.recordDatabaseOperation(tableName, operation, affectedRows + " rows");
            } else if (commandType == SqlCommandType.UPDATE && result instanceof Number) {
                Number num = (Number) result;
                int affectedRows = num.intValue();
                TraceContext.recordDatabaseOperation(tableName, operation, affectedRows + " rows");
            } else if (commandType == SqlCommandType.DELETE && result instanceof Number) {
                Number num = (Number) result;
                int affectedRows = num.intValue();
                TraceContext.recordDatabaseOperation(tableName, operation, affectedRows + " rows");
            }
        } catch (Exception e) {
            log.warn("Failed to record database operation", e);
        }
    }

    private String extractTableName(String statementId) {
        String[] parts = statementId.split("\\.");
        if (parts.length >= 2) {
            String mapperName = parts[parts.length - 2];
            return mapperName.replaceAll("Mapper$", "").toLowerCase();
        }
        return "unknown";
    }

    private Object extractId(Object row) {
        if (row == null) {
            return null;
        }
        try {
            Field idField = findField(row.getClass(), "id");
            if (idField != null) {
                idField.setAccessible(true);
                return idField.get(row);
            }
        } catch (Exception e) {
            log.debug("Could not extract id from object", e);
        }
        return row.toString();
    }

    private Field findField(Class<?> clazz, String fieldName) {
        while (clazz != null && clazz != Object.class) {
            try {
                return clazz.getDeclaredField(fieldName);
            } catch (NoSuchFieldException e) {
                clazz = clazz.getSuperclass();
            }
        }
        return null;
    }

    @Override
    public Object plugin(Object target) {
        if (target instanceof Executor) {
            return Interceptor.super.plugin(target);
        }
        return target;
    }

    @Override
    public void setProperties(Properties properties) {
    }
}
