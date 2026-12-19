package com.wkclz.micro.ds.client.mapper;

import com.wkclz.micro.ds.client.bean.entity.DsSource;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * Description: 数据源信息只读 Mapper（client 仅具备读取 ds_source 的能力，不继承 BaseMapper）
 * @author wangkaicun
 */
@Mapper
public interface DsSourceReadMapper {

    DsSource selectByCode(@Param("dsCode") String dsCode);

    List<DsSource> selectEnabled();

}
