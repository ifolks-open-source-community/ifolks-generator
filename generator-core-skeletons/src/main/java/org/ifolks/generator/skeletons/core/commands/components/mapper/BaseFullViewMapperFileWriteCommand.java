package org.ifolks.generator.skeletons.core.commands.components.mapper;

import java.io.File;
import java.io.IOException;

import org.ifolks.generator.model.domain.business.Bean;
import org.ifolks.generator.model.domain.business.Enumeration;
import org.ifolks.generator.model.domain.ui.ViewProperty;
import org.ifolks.generator.model.metadata.DataType;
import org.ifolks.generator.skeletons.commands.impl.typed.JavaFileWriteCommand;

public class BaseFullViewMapperFileWriteCommand extends JavaFileWriteCommand {

	private Bean bean;

	/*
	 * constructor
	 */
	public BaseFullViewMapperFileWriteCommand(Bean bean) {
		super(bean.myPackage.model.project.workspaceFolder + File.separator + bean.myPackage.model.componentsArtefactName + File.separator + bean.myPackage.model.javaSourcesFolder + File.separator
				+ bean.myPackage.baseFullViewMapperPackageName.replace(".", File.separator), bean.fullViewBean.baseMapperClassName);

		this.bean = bean;
	}

	@Override
	public boolean supportsSpecificCode() {
		return false;
	}

	@Override
	protected void fetchSpecificImports() {

		javaImports.add("import java.time.OffsetDateTime;");
		javaImports.add("import java.time.LocalDate;");
		javaImports.add("import java.math.BigDecimal;");
		javaImports.add("import org.springframework.beans.factory.annotation.Autowired;");
		javaImports.add("import org.springframework.stereotype.Component;");

        javaImports.add("import " + this.bean.myPackage.omPackageName + "." + this.bean.className + ";");
		javaImports.add("import " + this.bean.myPackage.formsPackageName + "." + this.bean.formBean.className + ";");
		javaImports.add("import " + this.bean.myPackage.formMapperPackageName + "." + this.bean.formBean.mapperClassName + ";");
		javaImports.add("import " + this.bean.myPackage.fullViewsPackageName + "." + this.bean.fullViewBean.className + ";");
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
		if (this.bean.isComponent) {
			javaImports.add("import " + this.bean.parentBean.myPackage.rightsManagerImplPackageName + "." + this.bean.parentBean.rightsManagerClassName + ";");
			javaImports.add("import " + this.bean.parentBean.myPackage.stateManagerImplPackageName + "." + this.bean.parentBean.stateManagerClassName + ";");
		} 
		else {
			javaImports.add("import " + this.bean.myPackage.rightsManagerImplPackageName + "." + this.bean.rightsManagerClassName + ";");
			javaImports.add("import " + this.bean.myPackage.stateManagerImplPackageName + "." + this.bean.stateManagerClassName + ";");
		}
	}
		

	@Override
	protected void writeContent() throws IOException {

		writeLine("package " + this.bean.myPackage.baseFullViewMapperPackageName + ";");
        skipLine();
        
        writeImports();
        skipLine();

        writeLine("/**");
        writeLine(" * auto generated mapper class file");
        writeLine(" * <br/>write modifications between specific code marks");
        writeLine(" * <br/>processed by ifolks-generator");
        writeLine(" */");
        skipLine();

        writeLine("@Component");
        writeLine("public class " + this.bean.fullViewBean.baseMapperClassName + " {");
        skipLine();
        
        if (this.bean.isComponent) {
			writeLine("@Autowired");
			writeLine("protected " + this.bean.parentBean.rightsManagerClassName + " " + this.bean.parentBean.rightsManagerObjectName + ";");
			
			writeLine("@Autowired");
			writeLine("protected " + this.bean.parentBean.stateManagerClassName + " " + this.bean.parentBean.stateManagerObjectName + ";");
		} 
		else {
			writeLine("@Autowired");
			writeLine("protected " + this.bean.rightsManagerClassName + " " + this.bean.rightsManagerObjectName + ";");
			
			writeLine("@Autowired");
			writeLine("protected " + this.bean.stateManagerClassName + " " + this.bean.stateManagerObjectName + ";");
		}
        skipLine();
        
        writeLine("@Autowired");
        writeLine("protected " + this.bean.formBean.mapperClassName + " formMapper;");
        skipLine();

        writeLine("/**");
		writeLine(" * mapping entity to view");
		writeLine(" */");
		writeLine("public " + this.bean.fullViewBean.className + " toView(" + this.bean.className + " " + this.bean.objectName + ") {");
		
		writeLine(bean.idType + " id = " + bean.objectName + ".getId();");
        writeLine(this.bean.formBean.className + " form = formMapper.toForm(" + this.bean.objectName + ");");

		if (this.bean.isComponent) {
			writeLine("boolean canUpdate = " 
					+ this.bean.parentBean.rightsManagerObjectName +".canUpdate" + this.bean.className + "(" + this.bean.objectName + ") && "
					+ this.bean.parentBean.stateManagerObjectName +".canUpdate" + this.bean.className + "(" + this.bean.objectName + ");");
			
			writeLine("boolean canDelete = " 
					+ this.bean.parentBean.rightsManagerObjectName + ".canDelete" + bean.className + "(" + this.bean.objectName + ")" 
					+ " && "
					+ this.bean.parentBean.stateManagerObjectName + ".canDelete" + bean.className + "(" + this.bean.objectName + ");");
		} 
		else {
			writeLine("boolean canUpdate = " 
					+ this.bean.rightsManagerObjectName +".canUpdate(" + this.bean.objectName + ") && "
					+ this.bean.stateManagerObjectName +".canUpdate(" + this.bean.objectName + ");");
			
			writeLine("boolean canDelete = " 
					+ this.bean.rightsManagerObjectName + ".canDelete(" + this.bean.objectName + ")" 
					+ " && "
					+ this.bean.stateManagerObjectName + ".canDelete(" + this.bean.objectName + ");");
		}		
		
		if (this.bean.fullViewBean != null && this.bean.fullViewBean.readOnlyProperties != null) {
			for (ViewProperty property : this.bean.fullViewBean.readOnlyProperties) {
				writeLine(property.javaType + " " + property.name + " = "
						+ buildSafeGetterExpression(this.bean.objectName, property.mappingPath) + ";");
			}
		}

		write("return new " + this.bean.fullViewBean.className + "(id, canUpdate, canDelete, form");
		if (this.bean.fullViewBean != null && this.bean.fullViewBean.readOnlyProperties != null) {
			for (ViewProperty property : this.bean.fullViewBean.readOnlyProperties) {
				write(", " + property.name);
			}
		}
		writeLine(");");
		writeLine("}");
		skipLine();
		
        writeLine("}");

	}


	

}
