package org.ifolks.generator.bash.launcher;

import org.ifolks.generator.bash.ApplicationConfig;
import org.ifolks.generator.components.metadata.validation.prompt.ValidationPrompter;
import org.ifolks.generator.model.domain.Project;
import org.ifolks.generator.model.metadata.ProjectMetaData;
import org.ifolks.generator.model.metadata.validation.ProjectValidationReport;
import org.ifolks.generator.services.CodeGenerator;
import org.ifolks.generator.services.ProjectLoader;
import org.ifolks.generator.services.ProjectMetaDataService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

/**
 * This class can be launched to execute code writing<br/>
 * Argument required : the workspace folder where the "data-model" folder will
 * be detected<br/>
 * Depending on the meta data that is going to be read, the main method will :
 * <li>load the project representation <li>build a tree of files that are going
 * to be written <li>launch a cascading writing of the files in the tree
 * 
 * @author Nicolas Thibault
 * 
 */
public class CodeGeneratorLauncher {

	/*
	 * logger
	 */
	private static final Logger logger = LoggerFactory.getLogger(CodeGeneratorLauncher.class);

	/**
	 * main method to be executed
	 * 
	 * @param args
	 *            0->the workspace folder where the "data-model" folder will be
	 *            detected
	 */
	public static void main(String[] args) {
		int exitCode = run(args);
		if (exitCode != 0) {
			System.exit(exitCode);
		}
	}

	public static int run(String[] args) {

		if (args == null || args.length < 1 || args[0] == null || args[0].isBlank()) {
			logger.error("Path is Mandatory");
			return 1;
		}
		String folderPath = args[0];
		boolean batch = false;
		boolean failOnWarning = false;

		for (int i = 1; i < args.length; i++) {
			String arg = args[i];
			if (arg == null || arg.isBlank()) {
				continue;
			}
			switch (arg) {
			case "--batch":
			case "--yes":
			case "-y":
				batch = true;
				break;
			case "--fail-on-warning":
				failOnWarning = true;
				break;
			default:
				if (arg.startsWith("-")) {
					logger.error("Unknown option for generate command: " + arg);
					return 1;
				}
				break;
			}
		}

		try (ConfigurableApplicationContext appContext = new AnnotationConfigApplicationContext(ApplicationConfig.class);) {
			logger.info("Context loaded");

			Project project;

			try {
				logger.info("start loading project");

				ProjectMetaDataService projectMetaDataService = appContext.getBean(ProjectMetaDataService.class);
				ProjectLoader projectLoader = appContext.getBean(ProjectLoader.class);

				ProjectMetaData projectMetaData = projectMetaDataService.loadProjectMetaData(folderPath);

				ProjectValidationReport report = projectMetaDataService.validate(projectMetaData);
				boolean shouldContinue = ValidationPrompter.promptOnValidation(report, batch, failOnWarning);
				if (!shouldContinue) {
					return 0;
				}

				project = projectLoader.loadProject(projectMetaData);

				logger.info("loading project " + project.projectName + " completed");

			} catch (Exception e) {
				logger.error("failed", e);
				return 1;
			}

			try {
				logger.info("start executing code writing");

				CodeGenerator codeGenerator = appContext.getBean(CodeGenerator.class);
				codeGenerator.generateCode(project);

				logger.info("executing code writing completed");

			} catch (Exception e) {
				logger.error("failed", e);
				return 1;
			}
		} catch (Exception e) {
			logger.error("failed", e);
			return 1;
		}

		return 0;
	}
}
