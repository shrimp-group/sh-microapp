package com.wkclz.micro.wxapp.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.wxapp.bean.entity.WxappUser;
import com.wkclz.micro.wxapp.mapper.WxappUserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 小程序用户服务单元测试（mock mapper，覆盖分页/创建/更新分支）
 */
@ExtendWith(MockitoExtension.class)
class WxappUserServiceTest {

    @Mock
    private WxappUserMapper mapper;

    private WxappUserService service;

    @BeforeEach
    void setUp() {
        service = new WxappUserService();
        // BaseService 泛型 mapper 字段无法通过 @InjectMocks 注入，手动注入
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    private Page<WxappUser> userPage() {
        WxappUser user = new WxappUser();
        user.setUserCode("U001");
        Page<WxappUser> page = new Page<>(1, 10);
        page.addAll(List.of(user));
        page.setTotal(1);
        return page;
    }

    @Test
    void getUserPageShouldWrapPageHelperResult() {
        when(mapper.getUserList(any(WxappUser.class))).thenReturn(userPage());
        WxappUser param = new WxappUser();
        param.setCurrent(1L);
        param.setSize(10L);

        PageData<WxappUser> pageData = service.getUserPage(param);

        assertEquals(1, pageData.getRecords().size());
        assertEquals("U001", pageData.getRecords().get(0).getUserCode());
    }

    @Test
    void createShouldInsertEntity() {
        WxappUser entity = new WxappUser();
        entity.setOpenId("openid");
        when(mapper.insert(entity)).thenReturn(1);

        assertSame(entity, service.create(entity));
        verify(mapper).insert(entity);
    }

    @Test
    void updateShouldThrowWhenRecordMissing() {
        WxappUser entity = new WxappUser();
        entity.setId(1L);
        when(mapper.selectById(any())).thenReturn(null);

        assertThrows(ValidationException.class, () -> service.update(entity));
    }

    @Test
    void updateShouldCopyIfNotNullAndSelectiveUpdate() {
        WxappUser entity = new WxappUser();
        entity.setId(1L);
        entity.setNickname("new-nick");
        entity.setMobile("13800138000");
        WxappUser existing = new WxappUser();
        existing.setId(1L);
        existing.setNickname("old-nick");
        when(mapper.selectById(any())).thenReturn(existing);
        when(mapper.updateByIdSelective(any(WxappUser.class))).thenReturn(1);

        WxappUser updated = service.update(entity);

        assertEquals("new-nick", updated.getNickname());
        assertEquals("13800138000", updated.getMobile());
        verify(mapper).updateByIdSelective(any(WxappUser.class));
    }

}
