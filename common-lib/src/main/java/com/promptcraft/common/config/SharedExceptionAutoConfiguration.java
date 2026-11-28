package com.promptcraft.common.config;

import com.promptcraft.common.error.GlobalExceptionHandler;
import com.promptcraft.common.error.GlobalResponseHandler;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Import;

@AutoConfiguration
@Import({GlobalExceptionHandler.class, GlobalResponseHandler.class})
public class SharedExceptionAutoConfiguration {
}