package com.example.host;

import com.zqzqq.bootkits.loader.launcher.SpringBootstrap;
import com.zqzqq.bootkits.loader.launcher.SpringMainBootstrap;
import com.zqzqq.bootkits.web.annotation.EnableBrickWeb;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;

@SpringBootApplication
@EnableBrickWeb
public class TemplateHostApplication implements SpringBootstrap {

    public static void main(String[] args) {
        SpringMainBootstrap.launch(TemplateHostApplication.class, args);
    }

    @Override
    public void run(String[] args) {
        SpringApplication application = new SpringApplicationBuilder(TemplateHostApplication.class).build(args);
        application.run(args);
    }
}
