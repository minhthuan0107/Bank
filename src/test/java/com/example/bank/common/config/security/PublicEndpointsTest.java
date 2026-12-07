package com.example.bank.common.config.security;

import jakarta.annotation.security.PermitAll;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.http.HttpMethod;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every endpoint is either listed as public or protected by @PreAuthorize, never neither. */
class PublicEndpointsTest {

    record Handler(PublicEndpoints.Endpoint endpoint, boolean permitAll, boolean preAuthorize, String name) {}

    private static List<Handler> handlers() throws Exception {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        List<Handler> out = new ArrayList<>();
        for (var definition : scanner.findCandidateComponents("com.example.bank.controller")) {
            Class<?> type = Class.forName(definition.getBeanClassName());
            RequestMapping classMapping = AnnotatedElementUtils.findMergedAnnotation(type, RequestMapping.class);
            String base = classMapping == null || classMapping.path().length == 0 ? "" : classMapping.path()[0];
            base = base.replace("${api.prefix}", "");
            boolean classPreAuthorize = type.isAnnotationPresent(PreAuthorize.class);
            for (Method method : type.getDeclaredMethods()) {
                RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class);
                if (mapping == null) continue;
                String path = base + (mapping.path().length == 0 ? "" : mapping.path()[0]);
                HttpMethod verb = HttpMethod.valueOf(mapping.method()[0].name());
                out.add(new Handler(new PublicEndpoints.Endpoint(verb, path),
                        method.isAnnotationPresent(PermitAll.class),
                        classPreAuthorize || method.isAnnotationPresent(PreAuthorize.class),
                        type.getSimpleName() + "." + method.getName()));
            }
        }
        return out;
    }

    @Test void everyEndpointIsPublicOrProtected() throws Exception {
        Set<PublicEndpoints.Endpoint> listed = new HashSet<>(PublicEndpoints.API);
        List<String> problems = new ArrayList<>();
        for (Handler h : handlers()) {
            if (h.permitAll() && !listed.contains(h.endpoint())) {
                problems.add(h.name() + " has @PermitAll but is not in PublicEndpoints.API");
            }
            if (!h.preAuthorize() && !listed.contains(h.endpoint())) {
                problems.add(h.name() + " has no @PreAuthorize and is not public");
            }
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    @Test void everyPublicEndpointExists() throws Exception {
        Set<PublicEndpoints.Endpoint> existing = new HashSet<>();
        for (Handler h : handlers()) existing.add(h.endpoint());
        List<String> missing = PublicEndpoints.API.stream()
                .filter(e -> !existing.contains(e)).map(Object::toString).toList();
        assertTrue(missing.isEmpty(), "No controller for: " + missing);
    }
}
