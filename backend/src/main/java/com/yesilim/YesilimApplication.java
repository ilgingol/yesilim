package com.yesilim;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
// Yalnızca main() içerse de Spring bu sınıfı yapılandırma nesnesi olarak oluşturur; kurucusu gizlenemez.
@SuppressWarnings("checkstyle:HideUtilityClassConstructor")
public class YesilimApplication {

    public static void main(String[] args) {
        SpringApplication.run(YesilimApplication.class, args);
    }
}
