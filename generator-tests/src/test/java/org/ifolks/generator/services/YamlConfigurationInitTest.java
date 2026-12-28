package org.ifolks.generator.services;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.ifolks.generator.model.domain.Project;
import org.ifolks.generator.model.metadata.ProjectMetaData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

/**
 * GENERATOR-55 &amp; GENERATOR-73 : verify modular YAML configuration, logback-spring.xml,
 * and profile-agnostic Spring Boot DataSource / JPA / Transaction auto-configuration across generated modules.
 */
@SpringJUnitConfig(ApplicationConfig.class)
public class YamlConfigurationInitTest {

	@Autowired
	private ProjectMetaDataService service;

	@Autowired
	private ProjectLoader loader;

	@Autowired
	private CodeGenerator codeGenerator;

	@Test
	public void testInitGeneratesModularYamlConfigurations(@TempDir Path tempDir) throws IOException {
		ProjectMetaData projectMetaData = service.loadProjectMetaData("src/test/resources/projects/success/3");
		Project project = loader.loadProject(projectMetaData);
		project.workspaceFolder = tempDir.toString();
		project.dataSource = new org.ifolks.generator.model.metadata.datasources.DataSourceMetaData();
		project.dataSource.setDriverClassName("org.postgresql.Driver");
		project.dataSource.setUrl("jdbc:postgresql://localhost:5432/demo");
		project.dataSource.setUserName("postgres");
		project.dataSource.setPassword("postgres");
		project.dataSource.setDialect("org.hibernate.dialect.PostgreSQLDialect");

		codeGenerator.initProject(project);

		String prefix = project.projectName;

		// 0. Root POM (BOM + Spring Boot 4.2.0)
		String rootPom = Files.readString(tempDir.resolve("pom.xml"));
		assertTrue(rootPom.contains("<version>4.2.0</version>"));
		assertTrue(rootPom.contains("<artifactId>commons-bom</artifactId>"));
		assertFalse(rootPom.contains("<artifactId>commons-rest</artifactId>"));

		// 1. Components module (no redundant spring-tx or @EnableAspectJAutoProxy)
		Path componentsRes = tempDir.resolve(prefix + "-components/src/main/resources");
		assertTrue(Files.exists(componentsRes.resolve("components.yml")), "components.yml must be initialized");
		assertTrue(Files.exists(componentsRes.resolve("components-local.yml")), "components-local.yml must be initialized");
		String componentsBase = Files.readString(componentsRes.resolve("components.yml"));
		assertTrue(componentsBase.contains("default-property-inclusion: non_null"));
		String componentsLocal = Files.readString(componentsRes.resolve("components-local.yml"));
		assertTrue(componentsLocal.contains("traceSentBody: true"));
		assertTrue(componentsLocal.contains("traceReceivedBody: true"));
		assertFalse(componentsLocal.contains("printErrorStack"));
		String componentsPom = Files.readString(tempDir.resolve(prefix + "-components/pom.xml"));
		assertTrue(componentsPom.contains("<artifactId>commons-rest-client</artifactId>"));
		assertFalse(componentsPom.contains("<artifactId>spring-tx</artifactId>"));
		Path componentsConfig = tempDir.resolve(prefix + "-components/src/main/java/"
				+ project.model.componentsPackageName.replace('.', '/') + "/ComponentsConfig.java");
		String componentsConfigContent = Files.readString(componentsConfig);
		assertTrue(componentsConfigContent.contains("RestTwoWaysConsumerLoggingAspect"));
		assertFalse(componentsConfigContent.contains("@EnableAspectJAutoProxy"));

		// 1b. Services module (no ServicesConfig.java, no redundant spring-orm)
		String servicesPom = Files.readString(tempDir.resolve(prefix + "-services/pom.xml"));
		assertFalse(servicesPom.contains("<artifactId>spring-orm</artifactId>"));
		Path servicesJavaDir = tempDir.resolve(prefix + "-services/src/main/java/"
				+ project.model.servicesPackageName.replace('.', '/'));
		assertFalse(Files.exists(servicesJavaDir.resolve("ServicesConfig.java")),
				"ServicesConfig.java must not be generated; JpaTransactionManager is auto-configured by Spring Boot");

		// 2. Persistence module (profile-agnostic PersistenceConfig + standard spring.datasource.* / spring.jpa.*)
		Path persistenceJavaDir = tempDir.resolve(prefix + "-persistence/src/main/java/"
				+ project.model.persistencePackageName.replace('.', '/'));
		assertTrue(Files.exists(persistenceJavaDir.resolve("PersistenceConfig.java")),
				"Profile-agnostic PersistenceConfig.java must be initialized");
		assertFalse(Files.exists(persistenceJavaDir.resolve("LocalPersistenceConfig.java")),
				"Profile-locked LocalPersistenceConfig.java must not be generated");
		String persistenceConfigContent = Files.readString(persistenceJavaDir.resolve("PersistenceConfig.java"));
		assertTrue(persistenceConfigContent.contains("@EntityScan(basePackages = \"" + project.model.modelPackageName + "\")"));
		assertTrue(persistenceConfigContent.contains("@EnableJpaRepositories(basePackages = \"" + project.model.daoInterfacePackageName + "\")"));
		assertFalse(persistenceConfigContent.contains("@Profile"));

		Path persistenceRes = tempDir.resolve(prefix + "-persistence/src/main/resources");
		assertTrue(Files.exists(persistenceRes.resolve("persistence.yml")), "persistence.yml must be initialized");
		assertTrue(Files.exists(persistenceRes.resolve("persistence-local.yml")), "persistence-local.yml must be initialized");
		String persistenceCommon = Files.readString(persistenceRes.resolve("persistence.yml"));
		assertTrue(persistenceCommon.contains("open-in-view: false"));
		assertTrue(persistenceCommon.contains("ddl-auto: none"));
		String persistenceLocal = Files.readString(persistenceRes.resolve("persistence-local.yml"));
		assertTrue(persistenceLocal.contains("driver-class-name: org.postgresql.Driver"));
		assertTrue(persistenceLocal.contains("url: \"jdbc:postgresql://localhost:5432/demo\""));
		assertTrue(persistenceLocal.contains("username: \"postgres\""));
		assertTrue(persistenceLocal.contains("hikari:"));
		assertFalse(persistenceLocal.contains("db:"));
		assertFalse(persistenceLocal.contains("${project."), "Velocity placeholders must be resolved");

		// 3. REST module
		Path restRes = tempDir.resolve(prefix + "-rest/src/main/resources");
		assertTrue(Files.exists(restRes.resolve("application.yml")), "rest application.yml must be initialized");
		assertTrue(Files.exists(restRes.resolve("application-local.yml")), "rest application-local.yml must be initialized");
		assertTrue(Files.exists(restRes.resolve("logback-spring.xml")), "rest logback-spring.xml must be initialized");
		assertFalse(Files.exists(restRes.resolve("application.properties")), "rest application.properties must be removed");
		assertFalse(Files.exists(restRes.resolve("application-local.properties")), "rest application-local.properties must be removed");

		String restLogback = Files.readString(restRes.resolve("logback-spring.xml"));
		assertTrue(restLogback.contains("StructuredLogEncoder"));
		assertTrue(restLogback.contains("org.hibernate.orm.jdbc.error"));

		Path restJavaDir = tempDir.resolve(prefix + "-rest/src/main/java/"
				+ project.model.restControllerPackageName.replace('.', '/'));
		String restStarterContent = Files.readString(restJavaDir.resolve("ApplicationStarter.java"));
		assertTrue(restStarterContent.contains("@SpringBootApplication(scanBasePackages = {\""
				+ project.domainName + "." + project.projectName + "\"})"));
		assertFalse(restStarterContent.contains("HibernateJpaAutoConfiguration"));
		assertFalse(restStarterContent.contains("SpringBootServletInitializer"));

		String restAppConfigContent = Files.readString(restJavaDir.resolve("ApplicationConfig.java"));
		assertTrue(restAppConfigContent.contains("org.ifolks.commons.rest.server."));
		assertTrue(restAppConfigContent.contains("RestRequestContextFilter"));
		assertTrue(restAppConfigContent.contains("new RestExceptionHandler(accessLogger, errorLogger)"));
		assertTrue(restAppConfigContent.contains("new RestLoggingAspect(accessLogger)"));
		assertFalse(restAppConfigContent.contains("@EnableAspectJAutoProxy"));
		assertFalse(restAppConfigContent.contains("RestRequestAspect"));
		assertFalse(restAppConfigContent.contains("WebMvcConfigurer"));
		String restPom = Files.readString(tempDir.resolve(prefix + "-rest/pom.xml"));
		assertTrue(restPom.contains("<artifactId>commons-rest-server</artifactId>"));
		assertTrue(restPom.contains("<packaging>jar</packaging>"));
		assertFalse(restPom.contains("spring-boot-starter-tomcat"));
		String populatorPom = Files.readString(tempDir.resolve(prefix + "-populator/pom.xml"));
		assertFalse(populatorPom.contains("aspectjtools"));
		assertFalse(populatorPom.contains("aspectjweaver"));
		String testsPom = Files.readString(tempDir.resolve(prefix + "-tests/pom.xml"));
		assertFalse(testsPom.contains("aspectjtools"));
		assertFalse(testsPom.contains("aspectjweaver"));
		assertFalse(testsPom.contains("spring-orm"));

		String restApp = Files.readString(restRes.resolve("application.yml"));
		assertTrue(restApp.contains("classpath:components.yml"));
		assertTrue(restApp.contains("classpath:persistence.yml"));
		assertTrue(restApp.contains("context-path: /" + prefix + "-rest"));

		String restLocal = Files.readString(restRes.resolve("application-local.yml"));
		assertTrue(restLocal.contains("traceRequestBody: true"));
		assertTrue(restLocal.contains("traceResponseBody: true"));
		assertFalse(restLocal.contains("driverClassName"), "DB config must live in persistence-local.yml, not rest");

		// 4. Populator module
		Path populatorJavaDir = tempDir.resolve(prefix + "-populator/src/main/java/"
				+ project.model.populationPackageName.replace('.', '/'));
		String populatorStarterContent = Files.readString(populatorJavaDir.resolve("ApplicationStarter.java"));
		assertFalse(populatorStarterContent.contains("HibernateJpaAutoConfiguration"));

		Path populatorRes = tempDir.resolve(prefix + "-populator/src/main/resources");
		assertTrue(Files.exists(populatorRes.resolve("application.yml")), "populator application.yml must be initialized");
		assertTrue(Files.exists(populatorRes.resolve("application-local.yml")), "populator application-local.yml must be initialized");
		assertTrue(Files.exists(populatorRes.resolve("logback-spring.xml")), "populator logback-spring.xml must be initialized");
		assertFalse(Files.exists(populatorRes.resolve("application-local.properties")), "populator application-local.properties must be removed");

		String populatorApp = Files.readString(populatorRes.resolve("application.yml"));
		assertTrue(populatorApp.contains("classpath:components.yml"));
		assertTrue(populatorApp.contains("classpath:persistence.yml"));

		String populatorLocal = Files.readString(populatorRes.resolve("application-local.yml"));
		assertTrue(populatorLocal.contains("engine: " + project.databaseEngine));
		assertFalse(populatorLocal.contains("driverClassName"), "DB connection config must live in persistence-local.yml, not populator");

		// 5. Tests module (Spring Boot auto-configured HSQLDB + create-drop in application-junit.yml)
		Path testsRes = tempDir.resolve(prefix + "-tests/src/main/resources");
		assertTrue(Files.exists(testsRes.resolve("application.yml")), "tests application.yml must be initialized");
		assertTrue(Files.exists(testsRes.resolve("application-junit.yml")), "tests application-junit.yml must be initialized");
		assertTrue(Files.exists(testsRes.resolve("logback-spring.xml")), "tests logback-spring.xml must be initialized");
		assertFalse(Files.exists(testsRes.resolve("application.properties")), "tests application.properties must be removed");
		assertFalse(Files.exists(testsRes.resolve("logback.xml")), "tests logback.xml must be replaced by logback-spring.xml");

		String testsApp = Files.readString(testsRes.resolve("application.yml"));
		assertTrue(testsApp.contains("active: junit"));
		assertTrue(testsApp.contains("classpath:components.yml"));
		assertTrue(testsApp.contains("classpath:persistence.yml"));

		String testsJunitYml = Files.readString(testsRes.resolve("application-junit.yml"));
		assertTrue(testsJunitYml.contains("driver-class-name: org.hsqldb.jdbcDriver"));
		assertTrue(testsJunitYml.contains("url: \"jdbc:hsqldb:mem:" + prefix + "\""));
		assertTrue(testsJunitYml.contains("ddl-auto: create-drop"));
		assertFalse(testsJunitYml.contains("${project."), "Velocity placeholders must be resolved in application-junit.yml");

		Path testsJavaDir = tempDir.resolve(prefix + "-tests/src/main/java/"
				+ project.model.junitPackageName.replace('.', '/'));
		assertFalse(Files.exists(testsJavaDir.resolve("JUnitPersistenceConfig.java")),
				"JUnitPersistenceConfig.java must not be generated; HSQLDB is auto-configured via application-junit.yml");
		String testsAppConfigContent = Files.readString(testsJavaDir.resolve("ApplicationConfig.java"));
		assertTrue(testsAppConfigContent.contains("@SpringBootApplication(scanBasePackages = {\""
				+ project.domainName + "." + project.projectName + "\", \"org.ifolks.generator\"})"));
		assertFalse(testsAppConfigContent.contains("@SpringBootConfiguration"));
		assertFalse(testsAppConfigContent.contains("@PropertySource"));

		Path setupTest = tempDir.resolve(prefix + "-tests/src/test/java/"
				+ project.model.junitPackageName.replace('.', '/') + "/SetupTest.java");
		String setupTestContent = Files.readString(setupTest);
		assertTrue(setupTestContent.contains("@SpringBootTest(classes = ApplicationConfig.class)"));

		// 6. Angular UI module (Vitest + Angular 22.3 + no deprecated animations/karma)
		Path uiRoot = tempDir.resolve(prefix + "-ui");
		String uiPkg = Files.readString(uiRoot.resolve("package.json"));
		assertTrue(uiPkg.contains("\"vitest\""));
		assertTrue(uiPkg.contains("\"jsdom\""));
		assertTrue(uiPkg.contains("\"allowScripts\""));
		assertFalse(uiPkg.contains("@angular/animations"));
		assertFalse(uiPkg.contains("karma"));
		String angularJson = Files.readString(uiRoot.resolve("angular.json"));
		assertTrue(angularJson.contains("@angular/build:unit-test"));
		assertFalse(angularJson.contains("@angular/build:karma"));
		assertFalse(Files.exists(uiRoot.resolve("src/polyfills.ts")));
		assertFalse(Files.exists(uiRoot.resolve("src/test.ts")));

		// 7. Layered local platform scripts (GENERATOR-71)
		Path scriptsDir = tempDir.resolve("scripts/local");
		String[] expectedScripts = {
				"start-infra.ps1",
				"stop-infra.ps1",
				"build-platform.ps1",
				"populate-platform.ps1",
				"start-platform.ps1",
				"stop-platform.ps1"
		};
		for (String scriptName : expectedScripts) {
			Path scriptPath = scriptsDir.resolve(scriptName);
			assertTrue(Files.exists(scriptPath), scriptName + " must be initialized under scripts/local/");
			String content = Files.readString(scriptPath);
			assertFalse(content.contains("${project."), scriptName + " must not contain unresolved Velocity placeholders");
			assertFalse(content.contains("#[["), scriptName + " must not leak Velocity literal delimiters");
			assertFalse(content.contains("]]#"), scriptName + " must not leak Velocity literal delimiters");
		}
		String startInfra = Files.readString(scriptsDir.resolve("start-infra.ps1"));
		assertTrue(startInfra.contains("[int]$PostgresPort = 5432"), "Default Postgres port 5432 must be resolved when unset");
		String populateScript = Files.readString(scriptsDir.resolve("populate-platform.ps1"));
		assertTrue(populateScript.contains("$ProjectName = \"" + prefix + "\""));
		assertTrue(populateScript.contains("$DomainName  = \"" + project.domainName + "\""));
	}
}
