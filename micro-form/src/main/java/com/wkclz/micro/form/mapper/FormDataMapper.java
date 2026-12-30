package com.wkclz.micro.form.mapper;

import com.wkclz.micro.form.bean.dto.FormDataDto;
import com.wkclz.micro.form.bean.entity.FormData;
import com.wkclz.mybatis.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 表单数据实例表（form_data）Mapper
 */

@Mapper
public interface FormDataMapper extends BaseMapper<FormData> {

    /** 管理端数据分页：formCode 必选 + version/提交人/时间范围可选，提交时间倒序 */
    List<FormData> selectFormDataList(FormDataDto dto);

}
