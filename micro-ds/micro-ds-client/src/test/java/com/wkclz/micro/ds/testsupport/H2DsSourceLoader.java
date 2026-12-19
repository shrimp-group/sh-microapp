package com.wkclz.micro.ds.testsupport;

import com.baomidou.dynamic.datasource.creator.DataSourceProperty;
import com.wkclz.micro.ds.client.bean.entity.DsSource;
import com.wkclz.micro.ds.client.service.DsSourceLoader;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * 测试专用加载器：ds_source 行仍走父类校验（存在/启用/密码解密/URL 组装），
 * 仅对指定编码替换为 H2 内存库连接信息（生产 URL 组装仅支持 MySQL，测试不改生产分支）
 */
@Primary
@Component
public class H2DsSourceLoader extends DsSourceLoader {

    public static final String H2_URL = "jdbc:h2:mem:ds;DB_CLOSE_DELAY=-1";

    /**
     * 该编码的建池必然失败（驱动类不存在）
     */
    public static final String BAD_CODE = "bad_db";

    private final AtomicInteger loadCount = new AtomicInteger();

    @Override
    public DsSource load(String dsCode) {
        loadCount.incrementAndGet();
        return super.load(dsCode);
    }

    @Override
    public DataSourceProperty toProperty(DsSource ds) {
        DataSourceProperty property = super.toProperty(ds);
        String code = ds.getDsCode();
        if (code.startsWith("h2")) {
            property.setUrl(H2_URL);
            property.setDriverClassName("org.h2.Driver");
        } else if (BAD_CODE.equals(code)) {
            property.setUrl("jdbc:bad:unknown");
            property.setDriverClassName("no.such.Driver");
        }
        return property;
    }

    public int loadCount() {
        return loadCount.get();
    }

    public void resetLoadCount() {
        loadCount.set(0);
    }

}
