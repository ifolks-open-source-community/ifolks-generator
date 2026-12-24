package org.ifolks.generator.skeletons.angular.commands.i18n;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;

import org.ifolks.generator.model.domain.Package;
import org.ifolks.generator.model.domain.Project;
import org.ifolks.generator.model.domain.business.Bean;
import org.ifolks.generator.model.domain.business.EnumItem;
import org.ifolks.generator.model.domain.business.Enumeration;
import org.ifolks.generator.model.domain.ui.ViewProperty;
import org.ifolks.generator.skeletons.commands.impl.typed.JsonFileWriteCommand;

public class I18nModelJsonFileWriteCommand extends JsonFileWriteCommand {

	private Project project;

	public I18nModelJsonFileWriteCommand(Project project) {
		super(project.workspaceFolder + File.separator + project.model.tsUiArtefactName + File.separator + "src/assets/i18n", "model");
		this.project = project;
	}

	/**
	 * Collects all active model i18n keys and their default-locale labels in deterministic order.
	 */
	public static LinkedHashMap<String, String> collectModelEntries(Project project) {
		LinkedHashMap<String, String> entries = new LinkedHashMap<>();
		if (project == null || project.model == null || project.model.packages == null) {
			return entries;
		}
		for (Package myPackage : project.model.packages) {
			if (myPackage.beans != null) {
				for (Bean bean : myPackage.beans) {
					entries.put(bean.objectName + "List", bean.listRendering != null ? bean.listRendering : "");
					entries.put(bean.objectName + "Details", bean.detailRendering != null ? bean.detailRendering : "");

					java.util.List<ViewProperty> detailProperties = (bean.fullViewBean != null && bean.fullViewBean.properties != null)
							? bean.fullViewBean.properties
							: (bean.formBean != null ? bean.formBean.properties : null);
					if (detailProperties != null) {
						for (ViewProperty property : detailProperties) {
							entries.put(bean.objectName + property.capName, property.rendering != null ? property.rendering : "");
						}
					}
				}
			}

			if (myPackage.enumerations != null) {
				for (Enumeration enumeration : myPackage.enumerations) {
					if (enumeration.items != null) {
						for (EnumItem item : enumeration.items) {
							String label = (item.label != null && !item.label.isEmpty()) ? item.label : item.name;
							entries.put(enumeration.name + "." + item.name, label != null ? label : "");
						}
					}
				}
			}
		}
		return entries;
	}

	@Override
	protected void writeContent() throws IOException {
		LinkedHashMap<String, String> entries = collectModelEntries(project);
		write(I18nJsonHelper.formatFlatJsonObject(entries, "\n"));
	}
}
