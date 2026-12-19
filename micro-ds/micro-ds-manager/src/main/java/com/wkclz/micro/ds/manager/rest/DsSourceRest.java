package com.wkclz.micro.ds.manager.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.ds.manager.bean.req.DsSourceCreateReq;
import com.wkclz.micro.ds.manager.bean.req.DsSourceInfoReq;
import com.wkclz.micro.ds.manager.bean.req.DsSourcePageReq;
import com.wkclz.micro.ds.manager.bean.req.DsSourceRemoveReq;
import com.wkclz.micro.ds.manager.bean.req.DsSourceTestReq;
import com.wkclz.micro.ds.manager.bean.req.DsSourceUpdateReq;
import com.wkclz.micro.ds.manager.bean.resp.DsSourceCreateResp;
import com.wkclz.micro.ds.manager.bean.resp.DsSourceOptionResp;
import com.wkclz.micro.ds.manager.bean.resp.DsSourcePageResp;
import com.wkclz.micro.ds.manager.bean.resp.DsSourceResp;
import com.wkclz.micro.ds.manager.bean.resp.DsSourceTestResp;
import com.wkclz.micro.ds.manager.service.DsConnectionService;
import com.wkclz.micro.ds.manager.service.DsSourceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Description: 数据源维护 REST（分页/详情/选项/新增/修改/删除/测试连接）
 * @author wangkaicun
 */
@Tag(name = "1.数据源管理", description = "动态数据源维护接口")
@Slf4j
@RestController
@RequestMapping(Route.PREFIX)
@Validated
public class DsSourceRest {

    @Resource
    private DsSourceService dsSourceService;
    @Resource
    private DsConnectionService dsConnectionService;

    @Operation(summary = "1.数据源-分页查询", description = "按关键字（编码/名称）、状态、只读分页查询，记录附带连接参数、JDBC URL 与 pooled 状态，不含密码")
    @GetMapping(Route.SOURCE_PAGE)
    public R<PageData<DsSourcePageResp>> page(@Valid DsSourcePageReq req) {
        log.info("数据源分页查询, req={}", req);
        return R.ok(dsSourceService.page(req));
    }

    @Operation(summary = "2.数据源-详情", description = "按 ID 查询数据源详情，附带连接参数、JDBC URL 与是否已设置密码，不含密码")
    @GetMapping(Route.SOURCE_INFO)
    public R<DsSourceResp> info(@Valid DsSourceInfoReq req) {
        log.info("数据源详情查询, id={}", req.getId());
        return R.ok(dsSourceService.info(req));
    }

    @Operation(summary = "3.数据源-选项", description = "启用中的数据源选项（dsCode/dsName/readonly）")
    @GetMapping(Route.SOURCE_OPTIONS)
    public R<List<DsSourceOptionResp>> options() {
        log.info("数据源选项查询");
        return R.ok(dsSourceService.options());
    }

    @Operation(summary = "4.数据源-新增", description = "编码留空自动生成，密码必填；新增不建池")
    @PostMapping(Route.SOURCE_CREATE)
    public R<DsSourceCreateResp> create(@Valid @RequestBody DsSourceCreateReq req) {
        log.info("数据源新增, dsCode={}, dsName={}", req.getDsCode(), req.getDsName());
        return R.ok(dsSourceService.create(req));
    }

    @Operation(summary = "5.数据源-修改", description = "id+version 乐观锁，编码不可修改，密码留空表示不修改；成功后刷新活跃池")
    @PostMapping(Route.SOURCE_UPDATE)
    public R<Void> update(@Valid @RequestBody DsSourceUpdateReq req) {
        log.info("数据源修改, id={}, version={}", req.getId(), req.getVersion());
        dsSourceService.update(req);
        return R.ok();
    }

    @Operation(summary = "6.数据源-删除", description = "按 id/ids 逻辑删除，删除后刷新活跃池")
    @PostMapping(Route.SOURCE_REMOVE)
    public R<Integer> remove(@Valid @RequestBody DsSourceRemoveReq req) {
        log.info("数据源删除, req={}", req);
        return R.ok(dsSourceService.remove(req));
    }

    @Operation(summary = "7.数据源-测试连接", description = "以表单内容或已保存配置（仅传 id）建临时连接测试，返回结果、说明与耗时")
    @PostMapping(Route.SOURCE_TEST)
    public R<DsSourceTestResp> test(@Valid @RequestBody DsSourceTestReq req) {
        log.info("数据源测试连接, id={}, host={}", req.getId(), req.getHost());
        return R.ok(dsConnectionService.test(req));
    }

}
