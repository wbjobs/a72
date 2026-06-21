package com.chaos.mybatis.config;

import com.chaos.mybatis.ChaosColorInterceptor;
import org.apache.ibatis.session.SqlSessionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.annotation.PostConstruct;
import java.util.List;

@Configuration
@ConditionalOnClass({SqlSessionFactory.class})
public class ChaosMybatisAutoConfig {

    private static final Logger log = LoggerFactory.getLogger(ChaosMybatisAutoConfig.class);

    @Autowired(required = false)
    private List<SqlSessionFactory> sqlSessionFactories;

    @Bean
    public ChaosColorInterceptor chaosColorInterceptor() {
        return new ChaosColorInterceptor();
    }

    @PostConstruct
    public void registerInterceptor() {
        if (sqlSessionFactories != null) {
            ChaosColorInterceptor interceptor = chaosColorInterceptor();
            for (SqlSessionFactory factory : sqlSessionFactories) {
                factory.getConfiguration().addInterceptor(interceptor);
                log.info("ChaosColorInterceptor registered successfully");
            }
        }
    }
}
