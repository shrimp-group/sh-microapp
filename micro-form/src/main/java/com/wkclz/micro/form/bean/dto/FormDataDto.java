package com.wkclz.micro.form.bean.dto;

import com.wkclz.micro.form.bean.entity.FormData;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 表单数据实例查询扩展（分页条件：提交时间范围，含头含尾，前端负责格式转换）
 */

@Data
@EqualsAndHashCode(callSuper = false)
public class FormDataDto extends FormData {

    /**
     * 提交时间起过滤（含头，begin >=）
     */
    private String createTimeBegin;

    /**
     * 提交时间止过滤（含尾，end <=）
     */
    private String createTimeEnd;

}
