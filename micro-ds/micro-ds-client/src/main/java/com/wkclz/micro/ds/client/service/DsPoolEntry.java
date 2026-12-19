package com.wkclz.micro.ds.client.service;

import lombok.Data;

import javax.sql.DataSource;

/**
 * Description: 池注册表条目：引用计数、失效标记与最近访问时间仅在按编码的锁内修改
 * @author wangkaicun
 */
@Data
public class DsPoolEntry {

    private final String dsCode;

    private final DataSource dataSource;

    private final boolean readonly;

    /**
     * 在途引用数，建池注册时为 0，等待线程取得建池结果后计入引用
     */
    private int refCount;

    /**
     * 数据源信息变更后标记失效，引用归零即销毁
     */
    private boolean stale;

    private long lastAccessTime = System.currentTimeMillis();

    public DsPoolEntry(String dsCode, DataSource dataSource, boolean readonly) {
        this.dsCode = dsCode;
        this.dataSource = dataSource;
        this.readonly = readonly;
    }

}
