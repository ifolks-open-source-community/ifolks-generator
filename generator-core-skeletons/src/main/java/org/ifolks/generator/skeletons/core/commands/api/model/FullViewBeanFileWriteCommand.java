package org.ifolks.generator.skeletons.core.commands.api.model;

import java.io.File;
import java.io.IOException;

import org.ifolks.generator.model.domain.business.Bean;
import org.ifolks.generator.model.domain.business.Enumeration;
import org.ifolks.generator.model.domain.ui.ViewProperty;
import org.ifolks.generator.model.metadata.DataType;
import org.ifolks.generator.skeletons.commands.impl.typed.JavaFileWriteCommand;


public class FullViewBeanFileWriteCommand extends JavaFileWriteCommand {

	private Bean bean;
	/*
	 * constructor
	 */
	public FullViewBeanFileWriteCommand(Bean bean) {
        
		super(bean.myPackage.model.project.workspaceFolder + File.separator + bean.myPackage.model.apiArtefactName + File.separator + bean.myPackage.model.javaSourcesFolder + File.separator + bean.myPackage.fullViewsPackageName.replace(".",File.separator), bean.fullViewBean.className);
		
		this.bean = bean;
		
	}
	
	@Override
	protected void fetchSpecificImports() {
		javaImports.add("import java.time.OffsetDateTime;");
		javaImports.add("import java.time.LocalDate;");
		javaImports.add("import java.math.BigDecimal;");
		javaImports.add("import java.io.Serializable;");
		javaImports.add("import jakarta.validation.constraints.NotNull;");
		javaImports.add("import " + this.bean.myPackage.formsPackageName + "." + this.bean.formBean.className + ";");
		if (this.bean.fullViewBean != null && this.bean.fullViewBean.readOnlyProperties != null) {
			for (ViewProperty property : this.bean.fullViewBean.readOnlyProperties) {
				if (property.dataType != null && property.dataType.equals(DataType.ENUM) && property.javaType != null) {
					Enumeration enumeration = this.bean.myPackage.model.findEnumeration(property.javaType);
					if (enumeration != null) {
						javaImports.add("import " + enumeration.myPackage.enumsPackageName + "." + enumeration.className + ";");
					}
				}
			}
		}
	}
	
	
	@Override
	protected void writeContent() throws IOException {

		writeLine("package " + bean.myPackage.fullViewsPackageName + ";");
		skipLine();

		writeImports();
		skipLine();

		writeLine("/**");
		writeLine(" * auto generated full view record");
		writeLine(" * <br/>basic representation of what is going to be considered as model in MVC patterns");
		writeLine(" * <br/>write modifications between specific code marks");
		writeLine(" * <br/>processed by ifolks-generator");
		writeLine(" */");
		write("public record " + this.bean.fullViewBean.className + " (" + bean.idType + " id, boolean canUpdate, boolean canDelete, " + bean.formBean.className + " form");
		if (this.bean.fullViewBean != null && this.bean.fullViewBean.readOnlyProperties != null) {
			for (ViewProperty property : this.bean.fullViewBean.readOnlyProperties) {
				write(", " + property.javaType + " " + property.name);
			}
		}
		writeLine(") {");
		skipLine();
		
		writeNotOverridableContent();
		
		writeLine("}");

    }
}
