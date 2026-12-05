package com.example.springcourse;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
@SpringBootApplication
@EnableConfigurationProperties(LabSettings.class)
public class SpringCourseApplication {
    public static void main(String[] args){SpringApplication.run(SpringCourseApplication.class,args);}
}
