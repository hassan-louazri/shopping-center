package com.storebackend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpRequest;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponse;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.net.URI;
import java.util.List;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    @Override
    public void addErrorResponseInterceptors(List<ErrorResponse.Interceptor> interceptors) {
        // Keep the API's explicit problem fields across Spring 7's change to optional defaults.
        interceptors.add(new ErrorResponse.Interceptor() {
            @Override
            public void handleError(ProblemDetail problem, ErrorResponse error) {
                if (problem.getType() == null) problem.setType(URI.create("about:blank"));
            }

            @Override
            public void handleError(ProblemDetail problem, ErrorResponse error, HttpRequest request) {
                handleError(problem, error);
                if (problem.getInstance() == null) problem.setInstance(URI.create(request.getURI().getRawPath()));
            }
        });
    }
}
