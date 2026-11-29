package com.wkclz.micro.report.bean;

import com.wkclz.micro.report.bean.dto.ReportDefinitionDto;
import com.wkclz.micro.report.bean.dto.ReportDefinitionParamDto;
import com.wkclz.micro.report.bean.dto.ReportDefinitionResultDto;
import com.wkclz.micro.report.bean.entity.ReportDefinition;
import com.wkclz.micro.report.bean.entity.ReportDefinitionHis;
import com.wkclz.micro.report.bean.entity.ReportDefinitionParam;
import com.wkclz.micro.report.bean.entity.ReportDefinitionResult;
import com.wkclz.micro.report.bean.req.ReportDefinitionCreateReq;
import com.wkclz.micro.report.bean.req.ReportDefinitionHisInfoReq;
import com.wkclz.micro.report.bean.req.ReportDefinitionHisPageReq;
import com.wkclz.micro.report.bean.req.ReportDefinitionInfoReq;
import com.wkclz.micro.report.bean.req.ReportDefinitionPageReq;
import com.wkclz.micro.report.bean.req.ReportDefinitionParamCreateReq;
import com.wkclz.micro.report.bean.req.ReportDefinitionParamExtractReq;
import com.wkclz.micro.report.bean.req.ReportDefinitionParamListReq;
import com.wkclz.micro.report.bean.req.ReportDefinitionParamUpdateReq;
import com.wkclz.micro.report.bean.req.ReportDefinitionResultCreateReq;
import com.wkclz.micro.report.bean.req.ReportDefinitionResultExtractReq;
import com.wkclz.micro.report.bean.req.ReportDefinitionResultListReq;
import com.wkclz.micro.report.bean.req.ReportDefinitionResultUpdateReq;
import com.wkclz.micro.report.bean.req.ReportDefinitionTestReq;
import com.wkclz.micro.report.bean.req.ReportDefinitionUpdateReq;
import com.wkclz.micro.report.bean.req.ReportExecExportReq;
import com.wkclz.micro.report.bean.req.ReportExecInfoReq;
import com.wkclz.micro.report.bean.req.ReportExecQueryReq;
import com.wkclz.micro.report.bean.resp.ReportDefinitionHisPageResp;
import com.wkclz.micro.report.bean.resp.ReportDefinitionHisResp;
import com.wkclz.micro.report.bean.resp.ReportDefinitionPageResp;
import com.wkclz.micro.report.bean.resp.ReportDefinitionParamResp;
import com.wkclz.micro.report.bean.resp.ReportDefinitionResp;
import com.wkclz.micro.report.bean.resp.ReportDefinitionResultResp;
import com.wkclz.micro.report.bean.resp.ReportExecInfoResp;
import com.wkclz.micro.report.bean.resp.ReportExecOptionsResp;
import com.wkclz.micro.testsupport.CopyCoverageTestSupport;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * bean 包全量覆盖测试：
 * 4 个实体的手写 copy/copyIfNotNull 由 CopyCoverageTestSupport.coverAll 自动断言；
 * 3 个 Dto 的单参 copy(source) 签名不匹配自动扫描，在此逐一手动覆盖；
 * req/resp 无手写拷贝方法，coverAll 为安全空遍历兼实例化检查。
 */
class BeanCopyCoverageTest {

    /**
     * bean 包下全部类（entity/dto/req/resp）
     */
    private static List<Class<?>> allBeanClasses() {
        return List.of(
                // entity
                ReportDefinition.class,
                ReportDefinitionHis.class,
                ReportDefinitionParam.class,
                ReportDefinitionResult.class,
                // dto
                ReportDefinitionDto.class,
                ReportDefinitionParamDto.class,
                ReportDefinitionResultDto.class,
                // req
                ReportDefinitionCreateReq.class,
                ReportDefinitionHisInfoReq.class,
                ReportDefinitionHisPageReq.class,
                ReportDefinitionInfoReq.class,
                ReportDefinitionPageReq.class,
                ReportDefinitionParamCreateReq.class,
                ReportDefinitionParamExtractReq.class,
                ReportDefinitionParamListReq.class,
                ReportDefinitionParamUpdateReq.class,
                ReportDefinitionResultCreateReq.class,
                ReportDefinitionResultExtractReq.class,
                ReportDefinitionResultListReq.class,
                ReportDefinitionResultUpdateReq.class,
                ReportDefinitionTestReq.class,
                ReportDefinitionUpdateReq.class,
                ReportExecExportReq.class,
                ReportExecInfoReq.class,
                ReportExecQueryReq.class,
                // resp
                ReportDefinitionHisPageResp.class,
                ReportDefinitionHisResp.class,
                ReportDefinitionPageResp.class,
                ReportDefinitionParamResp.class,
                ReportDefinitionResp.class,
                ReportDefinitionResultResp.class,
                ReportExecInfoResp.class,
                ReportExecOptionsResp.class
        );
    }

    @Test
    void shouldEnumerateAllBeanClasses() {
        CopyCoverageTestSupport.coverAll(allBeanClasses());
    }

    @Test
    void definitionDtoCopyShouldCopyAllFields() {
        ReportDefinition source = new ReportDefinition();
        source.setReportCode("R001");
        source.setReportName("报表1");
        source.setResultType("PAGE");
        source.setEnableFlag(1);

        ReportDefinitionDto dto = ReportDefinitionDto.copy(source);

        assertNotNull(dto);
        assertEquals("R001", dto.getReportCode());
        assertEquals("报表1", dto.getReportName());
        assertEquals("PAGE", dto.getResultType());
        assertEquals(1, dto.getEnableFlag());
    }

    @Test
    void paramDtoCopyShouldCopyAllFields() {
        ReportDefinitionParam source = new ReportDefinitionParam();
        source.setReportCode("R001");
        source.setFieldCode("startDate");
        source.setFieldName("开始日期");

        ReportDefinitionParamDto dto = ReportDefinitionParamDto.copy(source);

        assertNotNull(dto);
        assertEquals("R001", dto.getReportCode());
        assertEquals("startDate", dto.getFieldCode());
        assertEquals("开始日期", dto.getFieldName());
    }

    @Test
    void resultDtoCopyShouldCopyAllFields() {
        ReportDefinitionResult source = new ReportDefinitionResult();
        source.setReportCode("R001");
        source.setFieldCode("userName");
        source.setFieldName("用户名");

        ReportDefinitionResultDto dto = ReportDefinitionResultDto.copy(source);

        assertNotNull(dto);
        assertEquals("R001", dto.getReportCode());
        assertEquals("userName", dto.getFieldCode());
        assertEquals("用户名", dto.getFieldName());
    }

    @Test
    void entityCopyShouldReturnTargetWhenSourceNull() {
        // coverAll 仅覆盖 source 非 null 的路径，source=null 直接返回 target 的分支在此补充
        ReportDefinition definitionTarget = new ReportDefinition();
        assertSame(definitionTarget, ReportDefinition.copy(null, definitionTarget));
        assertSame(definitionTarget, ReportDefinition.copyIfNotNull(null, definitionTarget));

        ReportDefinitionHis hisTarget = new ReportDefinitionHis();
        assertSame(hisTarget, ReportDefinitionHis.copy(null, hisTarget));
        assertNotNull(ReportDefinitionHis.copy(null, null));

        ReportDefinitionParam paramTarget = new ReportDefinitionParam();
        assertSame(paramTarget, ReportDefinitionParam.copy(null, paramTarget));
        assertSame(paramTarget, ReportDefinitionParam.copyIfNotNull(null, paramTarget));

        ReportDefinitionResult resultTarget = new ReportDefinitionResult();
        assertSame(resultTarget, ReportDefinitionResult.copy(null, resultTarget));
        assertSame(resultTarget, ReportDefinitionResult.copyIfNotNull(null, resultTarget));
    }

    @Test
    void definitionHisCopyShouldReturnTargetWhenSourceNull() {
        // ReportDefinitionHis.copy 的 target 为 null 分支（方法内自动创建）
        ReportDefinitionHis copied = ReportDefinitionHis.copy(null, null);
        assertNotNull(copied);
    }

}
