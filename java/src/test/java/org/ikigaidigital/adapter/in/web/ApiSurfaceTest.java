package org.ikigaidigital.adapter.in.web;

import org.ikigaidigital.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class ApiSurfaceTest {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    @Test
    void theOpenApiDocumentListsExactlyTwoOperations() {
        assertThat(mvc.get().uri("/v3/api-docs")).hasStatusOk().bodyJson()
                .hasPathSatisfying("$.paths", paths -> paths.assertThat().asMap()
                        .containsOnlyKeys("/time-deposits", "/time-deposits/update-balances"))
                .hasPathSatisfying("$.paths['/time-deposits']", path -> path.assertThat().asMap()
                        .containsOnlyKeys("get"))
                .hasPathSatisfying("$.paths['/time-deposits/update-balances']", path -> path.assertThat().asMap()
                        .containsOnlyKeys("post"));
    }

    /** Also catches an endpoint that is hidden from the OpenAPI document. */
    @Test
    void theApplicationHasExactlyTwoHandlerMethods() {
        assertThat(handlerMapping.getHandlerMethods().values())
                .filteredOn(handler -> handler.getBeanType().getName().startsWith("org.ikigaidigital."))
                .hasSize(2);
    }
}
