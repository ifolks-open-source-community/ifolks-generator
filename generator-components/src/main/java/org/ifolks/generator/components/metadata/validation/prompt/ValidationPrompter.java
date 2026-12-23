package org.ifolks.generator.components.metadata.validation.prompt;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

import org.ifolks.generator.model.exception.ProjectInitFailureException;
import org.ifolks.generator.model.metadata.validation.ProjectValidationReport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ValidationPrompter {
	
	private static final Logger logger = LoggerFactory.getLogger(ValidationPrompter.class);

	public static void promptOnValidation(ProjectValidationReport report) throws IOException {
		if (!promptOnValidation(report, false, false)) {
			System.exit(0);
		}
	}

	public static boolean promptOnValidation(ProjectValidationReport report, boolean batch, boolean failOnWarning) throws IOException {

		report.print();
		if (report.hasErrors) {
			throw new ProjectInitFailureException("validation.failed");
		}
		if (report.hasWarnings) {
			if (failOnWarning) {
				throw new ProjectInitFailureException("validation.warnings.failed");
			}
			if (batch) {
				logger.warn("Warnings were found during validation. Continuing automatically (--batch mode).");
				return true;
			}
			System.out.println("Warnings were found during validation. Do you wish to continue? [Y/n]");
			BufferedReader bufferRead = new BufferedReader(new InputStreamReader(System.in));
			String input = bufferRead.readLine();

			if (input == null || !("Y".equalsIgnoreCase(input.trim()) || input.trim().isEmpty())) {
				logger.warn("Aborting ...");
				return false;
			}
		}
		return true;
	}
}
