package org.ifolks.generator.bash.launcher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.ifolks.generator.components.metadata.validation.prompt.ValidationPrompter;
import org.ifolks.generator.model.exception.ProjectInitFailureException;
import org.ifolks.generator.model.metadata.validation.ProjectValidationReport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class CliLaunchersAndValidationPrompterTest {

	@Test
	public void testValidationPrompterBatchSkipsSystemInOnWarnings() throws IOException {
		ProjectValidationReport report = new ProjectValidationReport();
		report.add(null, null, "sample warning");

		InputStream originalIn = System.in;
		try {
			System.setIn(new InputStream() {
				@Override
				public int read() throws IOException {
					throw new AssertionError("System.in must not be read in --batch mode");
				}
			});
			assertTrue(ValidationPrompter.promptOnValidation(report, true, false));
		} finally {
			System.setIn(originalIn);
		}
	}

	@Test
	public void testValidationPrompterFailOnWarningThrows() {
		ProjectValidationReport report = new ProjectValidationReport();
		report.add(null, null, "sample warning");

		assertThrows(ProjectInitFailureException.class,
				() -> ValidationPrompter.promptOnValidation(report, false, true));
		assertThrows(ProjectInitFailureException.class,
				() -> ValidationPrompter.promptOnValidation(report, true, true));
	}

	@Test
	public void testValidationPrompterErrorsAlwaysThrowEvenInBatchMode() {
		ProjectValidationReport report = new ProjectValidationReport();
		report.addError(null, null, "fatal error");

		assertThrows(ProjectInitFailureException.class,
				() -> ValidationPrompter.promptOnValidation(report, true, false));
	}

	@Test
	public void testValidationPrompterInteractiveDeclineReturnsFalse() throws IOException {
		ProjectValidationReport report = new ProjectValidationReport();
		report.add(null, null, "sample warning");

		InputStream originalIn = System.in;
		try {
			System.setIn(new ByteArrayInputStream("n\n".getBytes(StandardCharsets.UTF_8)));
			assertFalse(ValidationPrompter.promptOnValidation(report, false, false));
		} finally {
			System.setIn(originalIn);
		}
	}

	@Test
	public void testCodeGeneratorLauncherReturnsNonZeroOnMissingWorkspaceAndUnknownFlag(@TempDir Path tempDir) {
		assertEquals(1, CodeGeneratorLauncher.run(new String[0]));
		assertEquals(1, CodeGeneratorLauncher.run(new String[] { tempDir.resolve("does-not-exist").toString() }));
		assertEquals(1, CodeGeneratorLauncher.run(new String[] { tempDir.toString(), "--unknown-flag" }));
	}

	@Test
	public void testMainLauncherExitCodes(@TempDir Path tempDir) {
		assertEquals(0, MainLauncher.run(new String[0]));
		assertEquals(0, MainLauncher.run(new String[] { "help" }));
		assertEquals(1, MainLauncher.run(new String[] { "unknown-command", tempDir.toString() }));
		assertEquals(1, MainLauncher.run(new String[] { "generate", tempDir.toString(), "--batch" }));
	}

	@Test
	public void testCodeGeneratorLauncherBatchAndFailOnWarningWithRealSkeleton(@TempDir Path tempDir) throws IOException {
		// Copy a valid SPRING_REST_ANGULAR skeleton into an isolated temp workspace
		Path sourceSkeleton = Path.of("..", "generator-tests", "src", "test", "resources", "projects", "success", "2", "data-model", "skeleton.xml");
		assertTrue(Files.exists(sourceSkeleton), "Test skeleton fixture must exist at " + sourceSkeleton.toAbsolutePath());

		Path dataModelDir = tempDir.resolve("data-model");
		Files.createDirectories(dataModelDir);
		Files.copy(sourceSkeleton, dataModelDir.resolve("skeleton.xml"));

		int batchResult = CodeGeneratorLauncher.run(new String[] { tempDir.toString(), "--batch" });
		assertEquals(0, batchResult, "--batch generation on valid skeleton must exit 0");

		// Invalid XML must return non-zero exit code 1
		Files.writeString(dataModelDir.resolve("skeleton.xml"), "<broken-xml", StandardCharsets.UTF_8);
		int invalidResult = CodeGeneratorLauncher.run(new String[] { tempDir.toString(), "--batch" });
		assertEquals(1, invalidResult, "Invalid skeleton.xml must exit with code 1");
	}
}
