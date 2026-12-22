package org.ifolks.generator.skeletons.core.commands.persistence;

import java.util.ArrayList;
import java.util.List;

import org.apache.commons.lang.StringUtils;
import org.ifolks.generator.model.domain.business.Bean;
import org.ifolks.generator.model.domain.business.OneToOne;
import org.ifolks.generator.model.domain.business.OneToOneComponent;
import org.ifolks.generator.model.domain.business.Property;
import org.ifolks.generator.model.util.naming.JavaClassNaming;

/**
 * Shared association alias graph builder for both static JPQL {@code @Query} methods
 * and dynamic JPA Criteria {@code Specification} classes.
 */
final class PersistenceAliasHelper {

	static final class Alias {
		public String propertyName;
		public String name;
		public String parentName;
		public String beanDataType;
		public String parentBeanDataType;
		public Bean bean;
		public Bean parentBean;
	}

	private PersistenceAliasHelper() {
	}

	static List<Alias> getReferenceAliases(Bean bean, String rootAlias) {
		return getAliases(bean, bean.cardinality, "", rootAlias, false);
	}

	static List<Alias> getAllAliases(Bean bean, String rootAlias) {
		List<Alias> aliasList = getAliases(bean, bean.properties.size(), "", rootAlias, true);

		for (OneToOne oneToOne : bean.oneToOneList) {
			Alias alias = new Alias();
			alias.propertyName = oneToOne.referenceBean.objectName;
			alias.parentName = rootAlias;
			alias.name = oneToOne.referenceBean.objectName;
			alias.parentBeanDataType = bean.className;
			alias.beanDataType = oneToOne.referenceBean.className;
			alias.parentBean = bean;
			alias.bean = oneToOne.referenceBean;
			aliasList.add(alias);
		}

		for (OneToOneComponent oneToOneComponent : bean.oneToOneComponentList) {
			Alias alias = new Alias();
			alias.propertyName = oneToOneComponent.referenceBean.objectName;
			alias.parentName = rootAlias;
			alias.name = oneToOneComponent.referenceBean.objectName;
			alias.parentBeanDataType = bean.className;
			alias.beanDataType = oneToOneComponent.referenceBean.className;
			alias.parentBean = bean;
			alias.bean = oneToOneComponent.referenceBean;
			aliasList.add(alias);
		}

		return aliasList;
	}

	private static List<Alias> getAliases(Bean bean, int size, String parentName, String rootAlias, boolean checkVisibility) {
		List<Alias> aliasList = new ArrayList<>();

		for (int i = 0; i < size; i++) {
			Property currentProperty = bean.properties.get(i);
			if ((!checkVisibility || currentProperty.visibility.isListVisible())
					&& currentProperty.referenceBean != null
					&& (!checkVisibility || !currentProperty.relation.isComponentLink())) {
				Alias alias = new Alias();
				alias.propertyName = currentProperty.name;
				alias.parentName = StringUtils.isEmpty(parentName) ? rootAlias : parentName;
				alias.name = StringUtils.isEmpty(parentName)
						? currentProperty.name
						: parentName + JavaClassNaming.getClassNameFromObjectName(currentProperty.name);
				alias.parentBeanDataType = bean.className;
				alias.beanDataType = currentProperty.javaType;
				alias.parentBean = bean;
				alias.bean = currentProperty.referenceBean;
				aliasList.add(alias);
				aliasList.addAll(getAliases(currentProperty, alias.name, rootAlias, checkVisibility));
			}
		}

		return aliasList;
	}

	private static List<Alias> getAliases(Property property, String parentName, String rootAlias, boolean checkVisibility) {
		if (property.embedded) {
			return getAliases(property.referenceBean, property.referenceBean.properties.size(), parentName, rootAlias, checkVisibility);
		} else {
			return getAliases(property.referenceBean, property.referenceBean.cardinality, parentName, rootAlias, checkVisibility);
		}
	}
}
