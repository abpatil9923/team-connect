package com.cdac.teamconnect;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class TeamconnectApiApplication {

	public static void main(String[] args) {
		SpringApplication.run(TeamconnectApiApplication.class, args);
	}

}
