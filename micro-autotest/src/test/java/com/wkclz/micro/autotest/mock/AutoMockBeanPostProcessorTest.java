package com.wkclz.micro.autotest.mock;

import com.wkclz.micro.autotest.fixture.mapper.FakeMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.GenericBeanDefinition;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * AutoMockBeanPostProcessor 单元测试：覆盖静态开关、未启用早退、null 类名/非 Mapper 跳过、
 * 真实 Mapper 替换为 Mockito mock（含实例 supplier 执行）、类加载失败兜底
 */
@ExtendWith(MockitoExtension.class)
class AutoMockBeanPostProcessorTest {

    @Mock
    private BeanDefinitionRegistry registry;

    @AfterEach
    void tearDown() {
        AutoMockBeanPostProcessor.disableMock();
    }

    @Test
    void staticSwitchShouldToggleMockFlag() {
        assertFalse(AutoMockBeanPostProcessor.isMockEnabled());
        AutoMockBeanPostProcessor.enableMock();
        assertTrue(AutoMockBeanPostProcessor.isMockEnabled());
        AutoMockBeanPostProcessor.disableMock();
        assertFalse(AutoMockBeanPostProcessor.isMockEnabled());
    }

    @Test
    void postProcessBeanDefinitionRegistryShouldSkipWhenDisabled() {
        new AutoMockBeanPostProcessor().postProcessBeanDefinitionRegistry(registry);
        verifyNoInteractions(registry);
    }

    @Test
    void postProcessBeanDefinitionRegistryShouldReplaceMapperBeansWithMocks() throws Exception {
        AutoMockBeanPostProcessor.enableMock();

        GenericBeanDefinition nullClassDef = new GenericBeanDefinition();
        GenericBeanDefinition plainDef = new GenericBeanDefinition();
        plainDef.setBeanClassName("java.lang.String");
        GenericBeanDefinition fakeMapperDef = new GenericBeanDefinition();
        fakeMapperDef.setBeanClassName("com.fake.mapper.NotExistingClass");
        GenericBeanDefinition mapperADef = new GenericBeanDefinition();
        mapperADef.setBeanClassName(FakeMapper.class.getName());
        GenericBeanDefinition mapperBDef = new GenericBeanDefinition();
        mapperBDef.setBeanClassName(FakeMapper.class.getName());

        when(registry.getBeanDefinitionNames()).thenReturn(new String[]{
            "nullClassBean", "plainBean", "fakeMapperBean", "mapperA", "mapperB"});
        // mapperA 第二次取定义时类名变为 null：覆盖二段循环中的 null 早退分支
        when(registry.getBeanDefinition("nullClassBean")).thenReturn(nullClassDef);
        when(registry.getBeanDefinition("plainBean")).thenReturn(plainDef);
        when(registry.getBeanDefinition("fakeMapperBean")).thenReturn(fakeMapperDef);
        when(registry.getBeanDefinition("mapperA")).thenReturn(mapperADef, nullClassDef);
        when(registry.getBeanDefinition("mapperB")).thenReturn(mapperBDef);

        AutoMockBeanPostProcessor processor = new AutoMockBeanPostProcessor();
        processor.postProcessBeanDefinitionRegistry(registry);
        processor.postProcessBeanFactory(mock(ConfigurableListableBeanFactory.class));

        // fakeMapperBean 类加载失败仅告警，mapperA 因类名置空被跳过，仅 mapperB 被替换
        verify(registry).removeBeanDefinition("mapperB");
        ArgumentCaptor<GenericBeanDefinition> captor = ArgumentCaptor.forClass(GenericBeanDefinition.class);
        verify(registry).registerBeanDefinition(eq("mapperB"), captor.capture());
        Object supplied = captor.getValue().getInstanceSupplier().get();
        assertNotNull(supplied);
        assertTrue(supplied instanceof FakeMapper);
    }
}
