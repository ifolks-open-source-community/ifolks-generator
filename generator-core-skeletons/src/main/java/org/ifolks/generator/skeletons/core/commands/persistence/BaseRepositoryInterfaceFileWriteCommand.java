package org.ifolks.generator.skeletons.core.commands.persistence;

import java.io.File;
import java.io.IOException;
import java.util.List;

import org.apache.commons.lang.StringUtils;
import org.ifolks.generator.model.domain.business.Bean;
import org.ifolks.generator.model.domain.business.Enumeration;
import org.ifolks.generator.model.domain.business.Property;
import org.ifolks.generator.model.domain.ui.ViewProperty;
import org.ifolks.generator.model.metadata.DataType;
import org.ifolks.generator.model.metadata.RelationType;
import org.ifolks.generator.model.metadata.SelectionMode;
import org.ifolks.generator.skeletons.commands.impl.typed.JavaFileWriteCommand;
import org.ifolks.generator.skeletons.core.commands.persistence.PersistenceAliasHelper.Alias;

public class BaseRepositoryInterfaceFileWriteCommand extends JavaFileWriteCommand {

	private static final String ROOT_ALIAS = "e";

	private Bean bean;

	public BaseRepositoryInterfaceFileWriteCommand(Bean bean) {
		super(bean.myPackage.model.project.workspaceFolder + File.separator + bean.myPackage.model.persistenceArtefactName + File.separator + bean.myPackage.model.javaSourcesFolder + File.separator
				+ bean.myPackage.baseDAOInterfacePackageName.replace(".", File.separator), bean.baseDaoInterfaceName);

		this.bean = bean;
	}

	@Override
	public boolean supportsSpecificCode() {
		return false;
	}

	@Override
	protected void fetchSpecificImports() {
		javaImports.add("import java.util.List;");
		javaImports.add("import java.time.OffsetDateTime;");
		javaImports.add("import java.time.LocalDate;");
		javaImports.add("import java.math.BigDecimal;");
		javaImports.add("import java.util.Optional;");

		javaImports.add("import jakarta.persistence.LockModeType;");

		javaImports.add("import org.springframework.data.jpa.repository.JpaRepository;");
		javaImports.add("import org.springframework.data.jpa.repository.JpaSpecificationExecutor;");
		javaImports.add("import org.springframework.data.jpa.repository.Lock;");
		javaImports.add("import org.springframework.data.jpa.repository.Query;");
		javaImports.add("import org.springframework.data.repository.query.Param;");
		javaImports.add("import org.springframework.data.jpa.domain.Specification;");
		javaImports.add("import org.springframework.data.domain.Pageable;");
		javaImports.add("import org.springframework.data.domain.PageRequest;");

		javaImports.add("import " + bean.myPackage.omPackageName + "." + bean.className + ";");
		javaImports.add("import " + bean.myPackage.filtersPackageName + "." + bean.basicViewBean.filter.className + ";");
		javaImports.add("import " + bean.myPackage.sortingsPackageName + "." + bean.basicViewBean.sortingClassName + ";");
		javaImports.add("import " + bean.myPackage.baseDAOInterfacePackageName.replace(".base", ".specifications") + "." + bean.className + "Specification;");
		if (bean.referenceViewProperties != null) {
			for (ViewProperty property : bean.referenceViewProperties) {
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
		writeLine("package " + bean.myPackage.baseDAOInterfacePackageName + ";");
		skipLine();
		writeImports();
		skipLine();

		writeLine("/**");
		writeLine(" * auto generated base repository interface file");
		writeLine(" * <br/>no modification should be done to this file");
		writeLine(" * <br/>processed by ifolks-generator");
		writeLine(" */");
		writeLine("public interface " + this.bean.baseDaoInterfaceName + " extends JpaRepository<" + this.bean.className + ", " + bean.idType + ">, JpaSpecificationExecutor<" + this.bean.className + "> {");
		skipLine();

		createFindByIdForUpdate();
		createBaseCrudOverrides();
		createLoadObjectList();
		createCount();
		createScroll();

		if (bean.cardinality > 0) {
			createExistsObject();
			createFindObject();
		}
		if (bean.selectable) {
			if (bean.selectionBehavior.selectionMode.equals(SelectionMode.AUTO_COMPLETE)) {
				createSearch();
			}
		}

		writeLine("}");
	}

	private void createFindByIdForUpdate() {
		writeLine("\t@Lock(LockModeType.PESSIMISTIC_WRITE)");
		writeLine("\t@Query(\"SELECT " + ROOT_ALIAS + " FROM " + bean.className + " " + ROOT_ALIAS + " WHERE " + ROOT_ALIAS + ".id = :id\")");
		writeLine("\tOptional<" + bean.className + "> findByIdForUpdate(@Param(\"id\") " + bean.idType + " id);");
		skipLine();
	}

	private void createBaseCrudOverrides() {
		String jpql = "SELECT " + ROOT_ALIAS + " FROM " + bean.className + " " + ROOT_ALIAS
				+ buildJoinClauses(PersistenceAliasHelper.getAllAliases(bean, ROOT_ALIAS), true);
		writeLine("\t@Query(\"" + jpql + "\")");
		writeLine("\tList<" + bean.className + "> loadAll();");
		skipLine();
	}

	private void createLoadObjectList() {
		List<Alias> fetchAliases = PersistenceAliasHelper.getAllAliases(bean, ROOT_ALIAS);
		for (Property property : bean.properties) {
			if (property.referenceBean != null && isManyToOneParent(property)) {
				String paramName = property.name + "Id";
				boolean parentAlreadyFetched = fetchAliases.stream().anyMatch(alias -> property.name.equals(alias.name));

				StringBuilder jpql = new StringBuilder();
				jpql.append("SELECT ").append(ROOT_ALIAS).append(" FROM ").append(bean.className).append(" ").append(ROOT_ALIAS);
				if (!parentAlreadyFetched) {
					jpql.append(" LEFT JOIN FETCH ").append(ROOT_ALIAS).append(".").append(property.name).append(" ").append(property.name);
				}
				jpql.append(buildJoinClauses(fetchAliases, true));
				jpql.append(" WHERE ");
				if (property.nullable) {
					jpql.append("(:").append(paramName).append(" IS NULL AND ").append(property.name).append(" IS NULL) OR ")
							.append(property.name).append(".id = :").append(paramName);
				} else {
					jpql.append(property.name).append(".id = :").append(paramName);
				}

				writeLine("\t@Query(\"" + jpql + "\")");
				writeLine("\tList<" + this.bean.className + "> loadListFrom" + property.capName + "(@Param(\"" + paramName + "\") " + property.referenceBean.idType + " " + paramName + ");");
				skipLine();
			}
		}
	}

	private void createCount() {
		writeLine("\tdefault Long count(" + bean.basicViewBean.filter.className + " filter) {");
		writeLine("\t\treturn count(" + bean.className + "Specification.filterBy(filter));");
		writeLine("\t}");
		skipLine();

		for (Property property : bean.properties) {
			if (property.referenceBean != null && isManyToOneParent(property)) {
				String paramName = property.name + "Id";
				StringBuilder jpql = new StringBuilder();
				jpql.append("SELECT COUNT(").append(ROOT_ALIAS).append(") FROM ").append(bean.className).append(" ").append(ROOT_ALIAS);
				if (property.nullable) {
					jpql.append(" LEFT JOIN ").append(ROOT_ALIAS).append(".").append(property.name).append(" ").append(property.name)
							.append(" WHERE (:").append(paramName).append(" IS NULL AND ").append(property.name).append(" IS NULL) OR ")
							.append(property.name).append(".id = :").append(paramName);
				} else {
					jpql.append(" WHERE ").append(ROOT_ALIAS).append(".").append(property.name).append(".id = :").append(paramName);
				}

				writeLine("\t@Query(\"" + jpql + "\")");
				writeLine("\tLong countFrom" + property.capName + "(@Param(\"" + paramName + "\") " + property.referenceBean.idType + " " + paramName + ");");
				skipLine();

				if (property.relation.equals(RelationType.MANY_TO_ONE)) {
					writeLine("\tdefault Long countFrom" + property.capName + "(" + property.referenceBean.idType + " " + paramName + ", " + bean.basicViewBean.filter.className + " filter) {");
					writeLine("\t\tSpecification<" + bean.className + "> spec = Specification.where(" + bean.className + "Specification.filterBy" + property.capName + "Spec(" + paramName + "))");
					writeLine("\t\t\t.and(" + bean.className + "Specification.filterBy(filter));");
					writeLine("\t\treturn count(spec);");
					writeLine("\t}");
					skipLine();
				}
			}
		}
	}

	private void createScroll() {
		writeLine("\tdefault List<" + this.bean.className + "> scroll(" + bean.basicViewBean.filter.className + " filter, " + bean.basicViewBean.sortingClassName + " sorting, Long firstResult, Long maxResults) {");
		writeLine("\t\tint page = (firstResult == null || maxResults == null || maxResults == 0) ? 0 : (int)(firstResult / maxResults);");
		writeLine("\t\tint size = (maxResults == null || maxResults == 0) ? Integer.MAX_VALUE : maxResults.intValue();");
		writeLine("\t\tPageable pageable = PageRequest.of(page, size, " + bean.className + "Specification.getSort(sorting));");
		writeLine("\t\treturn findAll(" + bean.className + "Specification.filterBy(filter), pageable).getContent();");
		writeLine("\t}");
		skipLine();

		for (Property property : bean.properties) {
			if (property.referenceBean != null && property.relation.equals(RelationType.MANY_TO_ONE)) {
				writeLine("\tdefault List<" + this.bean.className + "> scrollFrom" + property.capName + "(" + property.referenceBean.idType + " " + property.name + "Id, " + bean.basicViewBean.filter.className + " filter, " + bean.basicViewBean.sortingClassName + " sorting, Long firstResult, Long maxResults) {");
				writeLine("\t\tint page = (firstResult == null || maxResults == null || maxResults == 0) ? 0 : (int)(firstResult / maxResults);");
				writeLine("\t\tint size = (maxResults == null || maxResults == 0) ? Integer.MAX_VALUE : maxResults.intValue();");
				writeLine("\t\tPageable pageable = PageRequest.of(page, size, " + bean.className + "Specification.getSort(sorting));");
				writeLine("\t\tSpecification<" + bean.className + "> spec = Specification.where(" + bean.className + "Specification.filterBy" + property.capName + "Spec(" + property.name + "Id))");
				writeLine("\t\t\t.and(" + bean.className + "Specification.filterBy(filter));");
				writeLine("\t\treturn findAll(spec, pageable).getContent();");
				writeLine("\t}");
				skipLine();
			}
		}
	}

	private void createExistsObject() {
		String jpql = "SELECT CASE WHEN COUNT(" + ROOT_ALIAS + ") > 0 THEN true ELSE false END FROM " + bean.className + " " + ROOT_ALIAS
				+ buildJoinClauses(PersistenceAliasHelper.getReferenceAliases(bean, ROOT_ALIAS), false)
				+ " WHERE " + buildBusinessKeyPredicates();
		writeLine("\t@Query(\"" + jpql + "\")");
		write("\tboolean exists(");
		writeBusinessKeyParameters();
		writeLine(");");
		skipLine();
	}

	private void createFindObject() {
		String jpql = "SELECT " + ROOT_ALIAS + " FROM " + bean.className + " " + ROOT_ALIAS
				+ buildJoinClauses(PersistenceAliasHelper.getReferenceAliases(bean, ROOT_ALIAS), true)
				+ " WHERE " + buildBusinessKeyPredicates();
		writeLine("\t@Query(\"" + jpql + "\")");
		write("\tOptional<" + this.bean.className + "> find(");
		writeBusinessKeyParameters();
		writeLine(");");
		skipLine();
	}

	private void createSearch() {
		writeLine("\tdefault List<" + this.bean.className + "> search(String arg) {");
		writeLine("\t\treturn findAll(" + bean.className + "Specification.searchSpec(arg), PageRequest.of(0, 20)).getContent();");
		writeLine("\t}");
		skipLine();
	}

	private void writeBusinessKeyParameters() {
		boolean start = true;
		for (ViewProperty property : bean.referenceViewProperties) {
			if (start) {
				start = false;
			} else {
				write(", ");
			}
			write("@Param(\"" + property.name + "\") " + property.javaType + " " + property.name);
		}
	}

	private String buildBusinessKeyPredicates() {
		StringBuilder where = new StringBuilder();
		boolean start = true;
		for (ViewProperty property : bean.referenceViewProperties) {
			if (start) {
				start = false;
			} else {
				where.append(" AND ");
			}
			String alias = StringUtils.isEmpty(property.joinedAliasName) ? ROOT_ALIAS : property.joinedAliasName;
			String fieldExpr = alias + "." + property.lastPropertyName;
			if (property.nullable) {
				where.append("((:").append(property.name).append(" IS NULL AND ").append(fieldExpr).append(" IS NULL) OR ")
						.append(fieldExpr).append(" = :").append(property.name).append(")");
			} else {
				where.append(fieldExpr).append(" = :").append(property.name);
			}
		}
		return where.toString();
	}

	private String buildJoinClauses(List<Alias> aliases, boolean fetch) {
		StringBuilder joins = new StringBuilder();
		String joinKeyword = fetch ? " LEFT JOIN FETCH " : " LEFT JOIN ";
		for (Alias alias : aliases) {
			joins.append(joinKeyword).append(alias.parentName).append(".").append(alias.propertyName).append(" ").append(alias.name);
		}
		return joins.toString();
	}

	private boolean isManyToOneParent(Property property) {
		return property.relation.equals(RelationType.MANY_TO_ONE) || property.relation.equals(RelationType.MANY_TO_ONE_COMPONENT);
	}
}
