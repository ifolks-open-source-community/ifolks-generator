package org.ifolks.generator.components.metadata.factory.impl;

import java.util.ArrayList;
import java.util.List;

import org.ifolks.generator.components.metadata.factory.interfaces.FullViewBeanFactory;
import org.ifolks.generator.components.metadata.factory.interfaces.ViewPropertiesFactory;
import org.ifolks.generator.model.domain.business.Bean;
import org.ifolks.generator.model.domain.business.OneToMany;
import org.ifolks.generator.model.domain.ui.FullViewBean;
import org.ifolks.generator.model.domain.ui.ViewProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

@Component("javaFullViewBeanFactory")
public class JavaFullViewBeanFactory implements FullViewBeanFactory {

	@Autowired
	@Qualifier("javaViewPropertiesFactory")
	private ViewPropertiesFactory viewPropertiesFactory;

	@Override
	public FullViewBean getFullViewBean(Bean bean) {
				
		FullViewBean fullViewBean = new FullViewBean();
		
		fullViewBean.className = bean.className + "FullView";
		fullViewBean.objectName = bean.objectName + "FullView";
		
		fullViewBean.baseMapperClassName = fullViewBean.className + "BaseMapper";
		fullViewBean.mapperClassName = fullViewBean.className + "Mapper";
		fullViewBean.mapperObjectName = fullViewBean.objectName + "Mapper";

		fullViewBean.properties = viewPropertiesFactory.getFullViewProperties(bean);
		fullViewBean.readOnlyProperties = extractReadOnlyProperties(fullViewBean.properties);
		
		return fullViewBean;
	}
	
	
	@Override
	public FullViewBean getFullViewBean(OneToMany oneToMany) {
		
		FullViewBean fullViewBean = new FullViewBean();
		
		Bean bean = oneToMany.referenceBean;
		
		fullViewBean.className = bean.className + "FullView";
		fullViewBean.objectName = bean.objectName + "FullView";
		
		fullViewBean.baseMapperClassName = fullViewBean.className + "BaseMapper";
		fullViewBean.mapperClassName = fullViewBean.className + "Mapper";
		fullViewBean.mapperObjectName = fullViewBean.objectName + "Mapper";

		fullViewBean.properties = viewPropertiesFactory.getFullViewProperties(oneToMany);
		fullViewBean.readOnlyProperties = extractReadOnlyProperties(fullViewBean.properties);
		
		return fullViewBean;
	}

	private List<ViewProperty> extractReadOnlyProperties(List<ViewProperty> properties) {
		List<ViewProperty> readOnly = new ArrayList<>();
		if (properties != null) {
			for (ViewProperty property : properties) {
				if (!property.editable) {
					readOnly.add(property);
				}
			}
		}
		return readOnly;
	}
}
