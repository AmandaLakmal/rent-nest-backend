package com.rentnest.rentnest.config;

import java.io.IOException;
import java.time.Duration;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/** Serves the built React app. Its own pages, such as /landlord/leases, all start from index.html. */
@Configuration
public class WebConfig implements WebMvcConfigurer {
    private static final String APP = "classpath:/static/";

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Vite puts a code in these file names that changes with the content.
        registry.addResourceHandler("/assets/**").addResourceLocations(APP + "assets/")
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable());
        registry.addResourceHandler("/**").addResourceLocations(APP).setCacheControl(CacheControl.noCache())
                .resourceChain(false).addResolver(new AppPages());
    }

    private static class AppPages extends PathResourceResolver {
        @Override
        protected Resource getResource(String path, Resource location) throws IOException {
            Resource file = super.getResource(path, location);
            // A missing file or an unknown API address is a real 404.
            if (file != null || path.startsWith("api/") || path.contains(".")) {
                return file;
            }
            return super.getResource("index.html", location);
        }
    }
}
