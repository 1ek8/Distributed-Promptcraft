package com.promptcraft.common.config;

import com.promptcraft.common.error.GlobalExceptionHandler;
import com.promptcraft.common.error.GlobalResponseHandler;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Import;

@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(name = "org.springframework.web.servlet.HandlerExceptionResolver")
@Import({GlobalExceptionHandler.class, GlobalResponseHandler.class})
public class SharedExceptionAutoConfiguration {
}