package com.signboard.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final AppProperties props;

    public WebConfig(AppProperties props) {
        this.props = props;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        String[] origins = props.corsOrigins().stream()
                .map(String::trim).filter(s -> !s.isEmpty()).toArray(String[]::new);
        if (origins.length == 0) origins = new String[] {"http://localhost:5173", "http://127.0.0.1:5173"};
        registry.addMapping("/api/**")
                .allowedOriginPatterns(origins)
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true);
        registry.addMapping("/files/**")
                .allowedOriginPatterns(origins)
                .allowedMethods("GET");
    }
}
