package com.wkclz.micro.shorturl;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

@Configuration
@MapperScan({"com.wkclz.micro.shorturl.mapper"})
@ComponentScan(basePackages = {"com.wkclz.micro.shorturl"})
public class ShorturlAutoConfig {
}
