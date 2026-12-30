package com.wkclz.micro.validate;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

@Configuration
@MapperScan({"com.wkclz.micro.validate.mapper"})
@ComponentScan(basePackages = {"com.wkclz.micro.validate"})
public class ValidateAutoConfig {
}
