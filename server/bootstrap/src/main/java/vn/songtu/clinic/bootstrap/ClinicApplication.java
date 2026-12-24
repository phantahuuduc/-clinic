package vn.songtu.clinic.bootstrap;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = {"vn.songtu.clinic.bootstrap", "vn.songtu.clinic.web"})
public class ClinicApplication {

    public static void main(String[] args) { SpringApplication.run(ClinicApplication.class, args); }
}
