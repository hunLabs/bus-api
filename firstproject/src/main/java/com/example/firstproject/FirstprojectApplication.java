//package com.example.firstproject;
//
//import com.example.firstproject.entity.Bus;
//import com.example.firstproject.repository.BusRepository;
//import org.springframework.boot.SpringApplication;
//import org.springframework.boot.autoconfigure.SpringBootApplication;
//import org.springframework.boot.autoconfigure.domain.EntityScan;
//import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
//
//@SpringBootApplication
//public class FirstprojectApplication {
//
//	public static void main(String[] args) {
//		SpringApplication.run(FirstprojectApplication.class, args);
//	}
//
//}



// Bus DB 대상으로 동작(250821 - 16:00)
package com.example.firstproject;

import com.example.firstproject.entity.Bus;
import com.example.firstproject.repository.BusRepository;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;                // ← import
import org.springframework.data.jpa.repository.config.EnableJpaRepositories; // ← import

@SpringBootApplication
@EntityScan(basePackageClasses = Bus.class)                          // ★ Bus 엔티티만 스캔
@EnableJpaRepositories(basePackageClasses = BusRepository.class)     // ★ BusRepository만 스캔
public class FirstprojectApplication {
    public static void main(String[] args) {
        SpringApplication.run(FirstprojectApplication.class, args);
    }
}
