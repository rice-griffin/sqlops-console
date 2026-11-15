package cn.ricegriffin.sqlops;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@MapperScan("cn.ricegriffin.sqlops.workflow")
public class SqlOpsApplication {

    public static void main(String[] args) {
        SpringApplication.run(SqlOpsApplication.class, args);
    }
}
