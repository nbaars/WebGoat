/*
 * SPDX-FileCopyrightText: Copyright © 2017 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.webwolf;

import jakarta.annotation.PostConstruct;
import java.io.File;
import org.owasp.webgoat.container.UserInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.converter.HttpMessageConverters;
import org.springframework.http.converter.xml.JacksonXmlHttpMessageConverter;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class MvcConfiguration implements WebMvcConfigurer {

  /**
   * jackson-dataformat-xml is on the classpath for the "Secure defaults" lesson only. Without this,
   * Spring would answer in XML whenever a browser asks for it (its Accept header prefers
   * application/xml over the wildcard), which breaks forms that are posted from another page.
   */
  @Override
  public void configureMessageConverters(HttpMessageConverters.ServerBuilder builder) {
    builder.configureMessageConvertersList(
        converters -> converters.removeIf(JacksonXmlHttpMessageConverter.class::isInstance));
  }

  @Value("${webwolf.fileserver.location}")
  private String fileLocation;

  @Override
  public void addResourceHandlers(ResourceHandlerRegistry registry) {
    registry.addResourceHandler("/files/**").addResourceLocations("file:///" + fileLocation + "/");

    registry.addResourceHandler("/css/**").addResourceLocations("classpath:/webwolf/static/css/");
    registry.addResourceHandler("/js/**").addResourceLocations("classpath:/webwolf/static/js/");
    registry
        .addResourceHandler("/images/**")
        .addResourceLocations("classpath:/webwolf/static/images/");
  }

  @Override
  public void addViewControllers(ViewControllerRegistry registry) {
    registry.addViewController("/login").setViewName("webwolf-login");
    registry.addViewController("/home").setViewName("home");
    registry.addViewController("/").setViewName("home");
  }

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(new UserInterceptor());
  }

  @PostConstruct
  public void createDirectory() {
    File file = new File(fileLocation);
    if (!file.exists()) {
      file.mkdirs();
    }
  }
}
