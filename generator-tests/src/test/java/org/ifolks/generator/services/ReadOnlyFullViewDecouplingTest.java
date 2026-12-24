package org.ifolks.generator.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.List;

import org.ifolks.generator.model.domain.Project;
import org.ifolks.generator.model.domain.business.Bean;
import org.ifolks.generator.model.domain.business.OneToMany;
import org.ifolks.generator.model.metadata.ColumnMetaData;
import org.ifolks.generator.model.metadata.DataType;
import org.ifolks.generator.model.metadata.PackageMetaData;
import org.ifolks.generator.model.metadata.ProjectMetaData;
import org.ifolks.generator.model.metadata.TableMetaData;
import org.ifolks.generator.skeletons.angular.commands.i18n.I18nModelJsonFileWriteCommand;
import org.ifolks.generator.skeletons.angular.commands.model.TsFormBeanFileWriteCommand;
import org.ifolks.generator.skeletons.angular.commands.model.TsFullViewBeanFileWriteCommand;
import org.ifolks.generator.skeletons.angular.commands.pages.details.HtmlDetailsComponentFileWriteCommand;
import org.ifolks.generator.skeletons.angular.commands.pages.details.TsDetailsComponentFileWriteCommand;
import org.ifolks.generator.skeletons.angular.commands.pages.modal.HtmlModalComponentFileWriteCommand;
import org.ifolks.generator.skeletons.angular.commands.pages.modal.TsModalComponentFileWriteCommand;
import org.ifolks.generator.skeletons.angular.commands.pages.modal.TsOneToManyModalComponentFileWriteCommand;
import org.ifolks.generator.skeletons.core.commands.api.model.FormBeanFileWriteCommand;
import org.ifolks.generator.skeletons.core.commands.api.model.FullViewBeanFileWriteCommand;
import org.ifolks.generator.skeletons.core.commands.components.mapper.BaseFormMapperFileWriteCommand;
import org.ifolks.generator.skeletons.core.commands.components.mapper.BaseFullViewMapperFileWriteCommand;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

@SpringJUnitConfig(ApplicationConfig.class)
public class ReadOnlyFullViewDecouplingTest {

	@Autowired
	private ProjectMetaDataService service;

	@Autowired
	private ProjectLoader loader;

	private TableMetaData findTable(List<PackageMetaData> packages, String tableName) {
		if (packages == null) {
			return null;
		}
		for (PackageMetaData pkg : packages) {
			if (pkg.getTables() != null) {
				for (TableMetaData t : pkg.getTables()) {
					if (tableName.equals(t.getName())) {
						return t;
					}
				}
			}
			TableMetaData nested = findTable(pkg.getPackages(), tableName);
			if (nested != null) {
				return nested;
			}
		}
		return null;
	}

	private void setColumnEditable(TableMetaData table, String colName, boolean editable) {
		for (ColumnMetaData col : table.getColumns()) {
			if (colName.equals(col.getName())) {
				col.setEditable(editable);
				return;
			}
		}
		throw new AssertionError("Column " + colName + " not found in table " + table.getName());
	}

	@Test
	public void testNonEditableFieldsMoveFromFormToFullViewAcrossJavaAngularAndI18n() throws IOException {
		ProjectMetaData metaData = service.loadProjectMetaData("src/test/resources/projects/success/2");
		TableMetaData foolTable = findTable(metaData.getPackages(), "FOOL");
		assertNotNull(foolTable);

		// Interleave editable=false and editable=true columns (including STRING, ENUM, BOOLEAN, DATETIME)
		setColumnEditable(foolTable, "CODE", false);
		setColumnEditable(foolTable, "STATUS", false);

		ColumnMetaData boolCol = new ColumnMetaData();
		boolCol.setName("BOOLEAN_FIELD");
		boolCol.setDataType(DataType.BOOLEAN);
		boolCol.setNullable(true);
		boolCol.setEditable(false);
		boolCol.setRendering("Boolean");
		foolTable.getColumns().add(boolCol);

		ColumnMetaData dtCol = new ColumnMetaData();
		dtCol.setName("DATETIME_FIELD");
		dtCol.setDataType(DataType.DATETIME);
		dtCol.setNullable(true);
		dtCol.setEditable(false);
		dtCol.setRendering("Date and time");
		foolTable.getColumns().add(dtCol);

		Project project = loader.loadProject(metaData);
		Bean foolBean = project.model.findBean("FOOL");
		Bean countryBean = project.model.findBean("COUNTRY");
		assertNotNull(foolBean);
		assertNotNull(countryBean);

		// 1. Model factory split
		assertFalse(foolBean.formBean.properties.stream().anyMatch(p -> "code".equals(p.name)));
		assertFalse(foolBean.formBean.properties.stream().anyMatch(p -> "status".equals(p.name)));
		assertFalse(foolBean.formBean.properties.stream().anyMatch(p -> "datetimeField".equals(p.name)));
		assertTrue(foolBean.formBean.properties.stream().anyMatch(p -> "label".equals(p.name)));

		assertEquals(List.of("code", "status", "booleanField", "datetimeField"),
				foolBean.fullViewBean.readOnlyProperties.stream().map(p -> p.name).toList());
		assertEquals("code", foolBean.fullViewBean.properties.get(0).name);
		assertEquals("label", foolBean.fullViewBean.properties.get(1).name);
		assertEquals("status", foolBean.fullViewBean.properties.get(2).name);

		// 2. Java Form & FullView records
		String javaForm = new FormBeanFileWriteCommand(foolBean).generateContent();
		assertFalse(javaForm.contains("String code"), "Non-editable field must not appear in Form record");
		assertFalse(javaForm.contains("FoolStatus status"));
		assertFalse(javaForm.contains("OffsetDateTime datetimeField"));
		assertTrue(javaForm.contains("@NotNull String label"), "Editable non-null field must remain in Form record");

		String javaFullView = new FullViewBeanFileWriteCommand(foolBean).generateContent();
		assertTrue(javaFullView.contains("import org.ifolks.demo.api.model.dummy.enums.FoolStatus;"));
		assertTrue(javaFullView.contains(
				"public record FoolFullView (String id, boolean canUpdate, boolean canDelete, FoolForm form, String code, FoolStatus status, Boolean booleanField, OffsetDateTime datetimeField)"));

		// Fully editable entity (Country) keeps exact unchanged FullView signature
		String countryFullView = new FullViewBeanFileWriteCommand(countryBean).generateContent();
		assertTrue(countryFullView.contains(
				"public record CountryFullView (Short id, boolean canUpdate, boolean canDelete, CountryForm form) {"));

		// 3. Java Mappers: BaseFormMapper skips non-editable columns (prevents mass-assignment); BaseFullViewMapper populates them
		String formMapper = new BaseFormMapperFileWriteCommand(foolBean).generateContent();
		assertFalse(formMapper.contains("fool.setCode("), "FormBaseMapper.toEntity must not mutate non-editable code");
		assertFalse(formMapper.contains("fool.setStatus("), "FormBaseMapper.toEntity must not mutate non-editable status");
		assertFalse(formMapper.contains("fool.setBooleanField("));
		assertFalse(formMapper.contains("fool.setDatetimeField("));
		assertTrue(formMapper.contains("fool.setLabel(foolForm.label());"));

		String fullViewMapper = new BaseFullViewMapperFileWriteCommand(foolBean).generateContent();
		assertTrue(fullViewMapper.contains("String code = fool.getCode();"));
		assertTrue(fullViewMapper.contains("FoolStatus status = fool.getStatus();"));
		assertTrue(fullViewMapper.contains("return new FoolFullView(id, canUpdate, canDelete, form, code, status, booleanField, datetimeField);"));

		// 4. TypeScript models
		String tsForm = new TsFormBeanFileWriteCommand(foolBean).generateContent();
		assertFalse(tsForm.contains("code: string;"));
		assertTrue(tsForm.contains("label: string;"));

		String tsFullView = new TsFullViewBeanFileWriteCommand(foolBean).generateContent();
		assertTrue(tsFullView.contains("code: string;"));
		assertTrue(tsFullView.contains("status: string;"));
		assertTrue(tsFullView.contains("booleanField: boolean;"));
		assertTrue(tsFullView.contains("datetimeField: Date;"));

		// 5. Angular Details HTML preserves exact skeleton.xml interleaving with read-only blocks
		String htmlDetails = new HtmlDetailsComponentFileWriteCommand(foolBean).generateContent();
		int codeIdx = htmlDetails.indexOf("{{ view.code }}");
		int labelIdx = htmlDetails.indexOf("formControlName=\"label\"");
		int statusIdx = htmlDetails.indexOf("'FoolStatus.' + view.status | i18n");
		int dtIdx = htmlDetails.indexOf("view.datetimeField | date:'yyyy-MM-ddTHH:mm:ssZ':'GMT'");
		assertTrue(codeIdx > 0 && labelIdx > codeIdx && statusIdx > labelIdx && dtIdx > statusIdx,
				"Details HTML must preserve skeleton.xml field order across read-only and editable fields");
		assertTrue(htmlDetails.contains("class=\"readonly-field\""));
		assertFalse(htmlDetails.contains("formControlName=\"code\""));

		// Angular Modal HTML hides read-only fields on create (view.id != null)
		String htmlModal = new HtmlModalComponentFileWriteCommand(foolBean).generateContent();
		assertTrue(htmlModal.contains("@if (view.id != null) {\n<div class=\"readonly-field\">"));
		assertFalse(htmlModal.contains("formControlName=\"code\""));

		// Angular TS FormGroup has no disabled:true controls and excludes read-only fields
		String tsDetails = new TsDetailsComponentFileWriteCommand(foolBean).generateContent();
		String tsModal = new TsModalComponentFileWriteCommand(foolBean).generateContent();
		assertFalse(tsDetails.contains("disabled:true"));
		assertFalse(tsDetails.contains("this.view.form.code"));
		assertFalse(tsModal.contains("disabled:true"));
		assertFalse(tsModal.contains("this.view.form.code"));

		// 6. i18n model.json still contains keys for all read-only fields
		String modelJson = new I18nModelJsonFileWriteCommand(project).generateContent();
		assertTrue(modelJson.contains("\"foolCode\": \"Code\""));
		assertTrue(modelJson.contains("\"foolStatus\": \"Status\""));
		assertTrue(modelJson.contains("\"foolDatetimeField\": \"Date and time\""));
	}

	@Test
	public void testOneToManyModalReadsNonEditableParentBusinessKeyFromFullView() throws IOException {
		ProjectMetaData metaData = service.loadProjectMetaData("src/test/resources/projects/success/1");
		TableMetaData countryTable = findTable(metaData.getPackages(), "COUNTRY");
		assertNotNull(countryTable);
		setColumnEditable(countryTable, "CODE", false);

		Project project = loader.loadProject(metaData);
		Bean countryBean = project.model.findBean("COUNTRY");
		assertNotNull(countryBean);
		assertFalse(countryBean.oneToManyList.isEmpty());
		OneToMany countryRegions = countryBean.oneToManyList.get(0);

		String modalTs = new TsOneToManyModalComponentFileWriteCommand(countryRegions).generateContent();
		assertTrue(modalTs.contains("this.view.form.countryCode = countryFullView.code;"),
				"When parent business key is editable=false, OneToMany modal must read it from parentFullView.<prop> instead of parentFullView.form.<prop>");
	}
}
