plugins {
	java
	id("org.springframework.boot") version "3.0.5"
	id("io.spring.dependency-management") version "1.1.0"
}

group = "com.companywe.communitydr"
version = "0.0.1-SNAPSHOT"
java.sourceCompatibility = JavaVersion.VERSION_17

configurations {
	compileOnly {
		extendsFrom(configurations.annotationProcessor.get())
	}
}

repositories {
	mavenCentral()
}

dependencies {
	// 사내 공통 라이브러리 (commons-response, commons-paging, commons-redis)
	implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar"))))

	implementation("org.springframework.boot:spring-boot-starter-web")
	implementation("org.springframework.boot:spring-boot-starter-data-jpa")
	implementation("org.springframework.boot:spring-boot-starter-validation")
	implementation("org.springframework.boot:spring-boot-starter-data-redis")
	implementation("org.springframework.boot:spring-boot-starter-security")
	implementation("org.apache.commons:commons-lang3:3.12.0")
	implementation("org.apache.commons:commons-collections4:4.4")
	implementation("io.hypersistence:hypersistence-utils-hibernate-60:3.5.2")
	implementation("org.apache.poi:poi-ooxml:5.2.5")

	compileOnly(group = "io.jsonwebtoken", name = "jjwt-api", version = "0.11.2")
	runtimeOnly(group = "io.jsonwebtoken", name = "jjwt-impl", version = "0.11.2")
	runtimeOnly(group = "io.jsonwebtoken", name = "jjwt-jackson", version = "0.11.2")

	runtimeOnly("org.postgresql:postgresql")

	implementation("com.querydsl:querydsl-jpa:5.0.0:jakarta")
	implementation("com.querydsl:querydsl-sql:5.0.0")
	annotationProcessor("com.querydsl:querydsl-apt:5.0.0:jakarta")

	compileOnly("org.projectlombok:lombok")
	annotationProcessor("org.projectlombok:lombok")

	annotationProcessor("jakarta.annotation:jakarta.annotation-api")
	annotationProcessor("jakarta.persistence:jakarta.persistence-api")

	testImplementation("org.springframework.boot:spring-boot-starter-test")
	testCompileOnly("org.projectlombok:lombok")
	testAnnotationProcessor("org.projectlombok:lombok")
}

tasks.withType<Test> {
	useJUnitPlatform()
}

springBoot {
	mainClass.set("com.companywe.communitydr.api.CommunityDrApiApplication")
}

val querydslDir = "$buildDir/generated/sources/annotationProcessor"

sourceSets {
	main {
		java.srcDirs("src/main/java", querydslDir)
	}
}

tasks.withType<JavaCompile> {
	options.encoding = "UTF-8"
	options.generatedSourceOutputDirectory.file(querydslDir)
	// 다른 자바 버전에서도 사용할 수 있도록 java.annotation.Generated 로 import 하도록 설정하는 코드
	options.compilerArgs.add("-Aquerydsl.generatedAnnotationClass=javax.annotation.Generated")
}

tasks {
	getByName<Delete>("clean") {
		delete.add(querydslDir)
	}
}
