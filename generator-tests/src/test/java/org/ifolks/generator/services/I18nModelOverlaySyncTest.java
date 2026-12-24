package org.ifolks.generator.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

import org.ifolks.generator.model.domain.Project;
import org.ifolks.generator.model.metadata.ProjectMetaData;
import org.ifolks.generator.skeletons.angular.commands.i18n.I18nJsonHelper;
import org.ifolks.generator.skeletons.angular.commands.i18n.I18nModelJsonFileWriteCommand;
import org.ifolks.generator.skeletons.angular.commands.i18n.I18nModelOverlayJsonFileWriteCommand;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

@SpringJUnitConfig(ApplicationConfig.class)
public class I18nModelOverlaySyncTest {

	@Autowired
	private ProjectMetaDataService service;

	@Autowired
	private ProjectLoader loader;

	private Project loadProjectInWorkspace(Path workspaceDir) {
		ProjectMetaData projectMetaData = service.loadProjectMetaData("src/test/resources/projects/success/2");
		projectMetaData.setWorkspaceFolder(workspaceDir.toString());
		return loader.loadProject(projectMetaData);
	}

	@Test
	public void testCreatesEmptyOverlayAndReportsAllMissingKeysOnFirstRun(@TempDir Path tempDir) throws IOException {
		Project project = loadProjectInWorkspace(tempDir);
		LinkedHashMap<String, String> activeEntries = I18nModelJsonFileWriteCommand.collectModelEntries(project);

		I18nModelOverlayJsonFileWriteCommand cmd = new I18nModelOverlayJsonFileWriteCommand(project, "fr_FR");
		cmd.execute();

		Path overlayPath = tempDir.resolve(project.model.tsUiArtefactName).resolve("src/assets/i18n/model_fr_FR.json");
		assertTrue(Files.exists(overlayPath));
		assertTrue(cmd.wasWritten());
		assertEquals("{}", Files.readString(overlayPath, StandardCharsets.UTF_8).trim());
		assertTrue(cmd.getPrunedKeys().isEmpty());
		assertEquals(new ArrayList<>(activeEntries.keySet()), cmd.getMissingKeys());
	}

	@Test
	public void testPrunesObsoleteKeysPreservesTranslationsAndAlignsOrder(@TempDir Path tempDir) throws IOException {
		Project project = loadProjectInWorkspace(tempDir);
		Path i18nDir = tempDir.resolve(project.model.tsUiArtefactName).resolve("src/assets/i18n");
		Files.createDirectories(i18nDir);
		Path overlayPath = i18nDir.resolve("model_fr_FR.json");

		// Write an out-of-order overlay containing active translations (with accents & quotes) and stale keys
		String initialJson = "{\r\n"
				+ "  \"FoolStatus.ACTIVE\": \"ACTIF\",\r\n"
				+ "  \"obsoleteDeletedColumn\": \"Ancien libellé\",\r\n"
				+ "  \"countryLabel\": \"Libellé \\\"Officiel\\\"\",\r\n"
				+ "  \"countryList\": \"Pays\",\r\n"
				+ "  \"anotherOrphanKey\": \"Orphelin\"\r\n"
				+ "}\r\n";
		Files.writeString(overlayPath, initialJson, StandardCharsets.UTF_8);

		I18nModelOverlayJsonFileWriteCommand cmd = new I18nModelOverlayJsonFileWriteCommand(project, "fr_FR");
		cmd.execute();

		assertTrue(cmd.wasWritten());
		assertEquals(List.of("obsoleteDeletedColumn", "anotherOrphanKey"), cmd.getPrunedKeys());
		assertTrue(cmd.getMissingKeys().contains("countryDetails"));
		assertFalse(cmd.getMissingKeys().contains("countryList"));

		String syncedRaw = Files.readString(overlayPath, StandardCharsets.UTF_8);
		assertTrue(syncedRaw.contains("\r\n"), "Existing CRLF line endings must be preserved");
		LinkedHashMap<String, String> synced = I18nJsonHelper.parseFlatJsonObject(syncedRaw);

		// Order must match model.json order (countryList -> countryLabel -> FoolStatus.ACTIVE)
		assertEquals(List.of("countryList", "countryLabel", "FoolStatus.ACTIVE"), new ArrayList<>(synced.keySet()));
		assertEquals("Pays", synced.get("countryList"));
		assertEquals("Libellé \"Officiel\"", synced.get("countryLabel"));
		assertEquals("ACTIF", synced.get("FoolStatus.ACTIVE"));

		// Second run on the already-synchronized overlay must not touch disk
		I18nModelOverlayJsonFileWriteCommand secondRun = new I18nModelOverlayJsonFileWriteCommand(project, "fr_FR");
		secondRun.execute();
		assertFalse(secondRun.wasWritten(), "Unchanged synchronized overlay must not be rewritten");
		assertTrue(secondRun.getPrunedKeys().isEmpty());
	}

	@Test
	public void testMalformedOverlayJsonIsNotClobbered(@TempDir Path tempDir) throws IOException {
		Project project = loadProjectInWorkspace(tempDir);
		Path i18nDir = tempDir.resolve(project.model.tsUiArtefactName).resolve("src/assets/i18n");
		Files.createDirectories(i18nDir);
		Path overlayPath = i18nDir.resolve("model_fr_FR.json");

		String brokenJson = "{ \"countryList\": \"Pays\", ";
		Files.writeString(overlayPath, brokenJson, StandardCharsets.UTF_8);

		I18nModelOverlayJsonFileWriteCommand cmd = new I18nModelOverlayJsonFileWriteCommand(project, "fr_FR");
		cmd.execute();

		assertFalse(cmd.wasWritten());
		assertEquals(brokenJson, Files.readString(overlayPath, StandardCharsets.UTF_8));
	}
}
