package com.wkclz.micro.k8s.utils;

import com.wkclz.core.exception.ValidationException;
import io.kubernetes.client.openapi.models.V1Pod;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class YamlUtilTest {

    private static final String POD_YAML = """
            apiVersion: v1
            kind: Pod
            metadata:
              name: p1
              namespace: ns1
            """;

    @Test
    void shouldInstantiateUtilityClass() {
        assertNotNull(new YamlUtil());
    }

    @Test
    void yamlToK8sObjectShouldParseTypedObject() {
        V1Pod pod = YamlUtil.yamlToK8sObject(POD_YAML, V1Pod.class);
        assertNotNull(pod);
        assertEquals("p1", pod.getMetadata().getName());
    }

    @Test
    void yamlToK8sObjectShouldParseGenericObject() {
        var k8sObject = YamlUtil.yamlToK8sObject(POD_YAML);
        assertNotNull(k8sObject);
        assertEquals("p1", ((V1Pod) k8sObject).getMetadata().getName());
    }

    @Test
    void yamlToK8sObjectShouldThrowWhenKindMissing() {
        // 无 kind 的映射 yaml：Yaml.load 抛 IOException，被包装为 ValidationException
        ValidationException ex = assertThrows(ValidationException.class,
                () -> YamlUtil.yamlToK8sObject("foo: bar"));
        assertTrue(ex.getMessage().contains("Missing kind"));
    }
}
