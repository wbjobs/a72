package com.chaos.servicec.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

@TableName("trace_records")
public class TraceRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("trace_id")
    private String traceId;

    @TableField("chaos_color")
    private String chaosColor;

    @TableField("service_name")
    private String serviceName;

    @TableField("service_hop")
    private Integer serviceHop;

    @TableField("trace_data")
    private String traceData;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTraceId() { return traceId; }
    public void setTraceId(String traceId) { this.traceId = traceId; }
    public String getChaosColor() { return chaosColor; }
    public void setChaosColor(String chaosColor) { this.chaosColor = chaosColor; }
    public String getServiceName() { return serviceName; }
    public void setServiceName(String serviceName) { this.serviceName = serviceName; }
    public Integer getServiceHop() { return serviceHop; }
    public void setServiceHop(Integer serviceHop) { this.serviceHop = serviceHop; }
    public String getTraceData() { return traceData; }
    public void setTraceData(String traceData) { this.traceData = traceData; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
