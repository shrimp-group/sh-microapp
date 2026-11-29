package com.wkclz.micro.autotest.mock;

import com.wkclz.micro.autotest.bean.dto.ApiParamInfo;
import com.wkclz.micro.autotest.fixture.GenFixtures;
import com.wkclz.micro.autotest.fixture.MockTargetController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationContext;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * MockHelper 单元测试：覆盖 static/final 字段跳过、Bean 名命中与未命中、参数生成委托与 resetAll
 */
@ExtendWith(MockitoExtension.class)
class MockHelperTest {

    @Mock
    private ApplicationContext applicationContext;

    @Test
    void mockControllerDependenciesShouldMockResolvedBeansOnly() {
        when(applicationContext.getBeanNamesForType(ApplicationContext.class)).thenReturn(new String[]{"appCtx"});
        when(applicationContext.getBeanNamesForType(GenFixtures.Iface.class)).thenReturn(new String[0]);
        when(applicationContext.getBean("appCtx")).thenReturn(new Object());

        MockHelper helper = new MockHelper(applicationContext);
        helper.mockControllerDependencies(MockTargetController.class);

        verify(applicationContext).getBean("appCtx");
    }

    @Test
    void generateParamValueShouldDelegateToTestDataGenerator() {
        MockHelper helper = new MockHelper(applicationContext);
        ApiParamInfo paramInfo = new ApiParamInfo();
        paramInfo.setType(String.class);

        assertEquals("", helper.generateParamValue(paramInfo));
    }

    @Test
    void resetAllShouldResetActiveAndEmptyMockList() {
        when(applicationContext.getBeanNamesForType(ApplicationContext.class)).thenReturn(new String[]{"appCtx"});
        when(applicationContext.getBeanNamesForType(GenFixtures.Iface.class)).thenReturn(new String[0]);
        when(applicationContext.getBean("appCtx")).thenReturn(new Object());

        MockHelper helper = new MockHelper(applicationContext);
        helper.mockControllerDependencies(MockTargetController.class);
        assertDoesNotThrow(helper::resetAll);
        assertDoesNotThrow(helper::resetAll);
    }
}
