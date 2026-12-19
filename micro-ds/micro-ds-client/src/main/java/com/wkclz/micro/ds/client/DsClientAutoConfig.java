package com.wkclz.micro.ds.client;

import com.baomidou.dynamic.datasource.spring.boot.autoconfigure.DynamicDataSourceAutoConfiguration;
import com.wkclz.micro.ds.client.config.DsRoutingConfig;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;

/**
 * 先于 baomidou 主自动配置处理，并以 @Import 使主库 dataSource 与路由定义同轮注册：
 * Spring Framework 7 将 @ComponentScan 扫出配置类的 @Bean 定义推迟到全部自动配置之后，
 * 若 DsRoutingConfig 仅靠扫描装配，baomidou 的同名 routing 会抢先注册为主库 bean。
 * 扫描时排除该配置类，防止扫描 + @Import 双注册。
 */
@AutoConfiguration
@AutoConfigureBefore(DynamicDataSourceAutoConfiguration.class)
@Import(DsRoutingConfig.class)
@ComponentScan(basePackages = {"com.wkclz.micro.ds.client"},
    excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = DsRoutingConfig.class))
@MapperScan(basePackages = {"com.wkclz.micro.ds.client.mapper"})
public class DsClientAutoConfig {
}
