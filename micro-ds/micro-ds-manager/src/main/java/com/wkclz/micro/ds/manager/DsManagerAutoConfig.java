package com.wkclz.micro.ds.manager;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

@Configuration
@ComponentScan(basePackages = {"com.wkclz.micro.ds.manager"})
@MapperScan(basePackages = {"com.wkclz.micro.ds.manager.mapper"})
public class DsManagerAutoConfig {
}
