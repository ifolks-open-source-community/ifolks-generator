package org.ifolks.generator.skeletons.angular.commands.i18n;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;

import org.ifolks.generator.model.domain.Project;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Synchronizes secondary locale model overlays ({@code model_<locale>.json}) against active keys
 * from {@code model.json}: preserves existing translations in deterministic {@code model.json}
 * order, prunes obsolete keys, and logs any missing translations without clobbering manual work.
 */
public class I18nModelOverlayJsonFileWriteCommand extends I18nOverlayJsonFileWriteCommand {

	private static final Logger logger = LoggerFactory.getLogger(I18nModelOverlayJsonFileWriteCommand.class);

	private final Project project;
	private final List<String> prunedKeys = new ArrayList<>();
	private final List<String> missingKeys = new ArrayList<>();
	private boolean written = false;

	public I18nModelOverlayJsonFileWriteCommand(Project project, String localeCode) {
		super(project, "model_" + localeCode);
		this.project = project;
	}

	public List<String> getPrunedKeys() {
		return Collections.unmodifiableList(prunedKeys);
	}

	public List<String> getMissingKeys() {
		return Collections.unmodifiableList(missingKeys);
	}

	public boolean wasWritten() {
		return written;
	}

	@Override
	public void execute() throws IOException {
		prunedKeys.clear();
		missingKeys.clear();
		written = false;

		LinkedHashMap<String, String> activeModelEntries = I18nModelJsonFileWriteCommand.collectModelEntries(project);

		Path parent = filePath.getParent();
		if (parent != null && !Files.exists(parent)) {
			Files.createDirectories(parent);
		}

		if (!Files.exists(filePath)) {
			missingKeys.addAll(activeModelEntries.keySet());
			Files.writeString(filePath, I18nJsonHelper.formatFlatJsonObject(Collections.emptyMap(), "\n"), fileType.getEncoding());
			written = true;
			logMissingSummary();
			return;
		}

		String existingContent = Files.readString(filePath, fileType.getEncoding());
		LinkedHashMap<String, String> existingEntries;
		try {
			existingEntries = I18nJsonHelper.parseFlatJsonObject(existingContent);
		} catch (IllegalArgumentException e) {
			logger.error("Skipping i18n overlay synchronization for {} because it does not contain a valid flat JSON object: {}",
					filePath.getFileName(), e.getMessage());
			return;
		}

		LinkedHashMap<String, String> synchronizedEntries = new LinkedHashMap<>();
		for (String activeKey : activeModelEntries.keySet()) {
			if (existingEntries.containsKey(activeKey)) {
				synchronizedEntries.put(activeKey, existingEntries.get(activeKey));
			} else {
				missingKeys.add(activeKey);
			}
		}

		for (String existingKey : existingEntries.keySet()) {
			if (!activeModelEntries.containsKey(existingKey)) {
				prunedKeys.add(existingKey);
			}
		}

		if (!prunedKeys.isEmpty()) {
			logger.info("Synchronized {}: pruned {} obsolete key(s): {}",
					filePath.getFileName(), prunedKeys.size(), String.join(", ", prunedKeys));
		}
		logMissingSummary();

		String lineSeparator = existingContent.contains("\r\n") ? "\r\n" : "\n";
		String updatedContent = I18nJsonHelper.formatFlatJsonObject(synchronizedEntries, lineSeparator);
		if (!normalizeLineEndings(existingContent).equals(normalizeLineEndings(updatedContent))) {
			Files.writeString(filePath, updatedContent, fileType.getEncoding());
			written = true;
		}
	}

	@Override
	protected void writeContent() throws IOException {
		writeLine("{}");
	}

	private void logMissingSummary() {
		if (!missingKeys.isEmpty()) {
			logger.warn("Missing {} translation(s) in {}: {}",
					missingKeys.size(), filePath.getFileName(), String.join(", ", missingKeys));
		}
	}

	private static String normalizeLineEndings(String value) {
		return value.replace("\r\n", "\n").trim();
	}
}
