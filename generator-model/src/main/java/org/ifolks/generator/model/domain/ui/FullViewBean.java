package org.ifolks.generator.model.domain.ui;

import java.util.ArrayList;
import java.util.List;

public class FullViewBean {
	
	public String className;
	public String objectName;
	
	public String baseMapperClassName;
	public String mapperClassName;
	public String mapperObjectName;

	/** All detail-visible properties in exact skeleton.xml declaration order (both editable and read-only). */
	public List<ViewProperty> properties = new ArrayList<>();

	/** Read-only (editable="false") detail-visible properties carried directly on FullView instead of Form. */
	public List<ViewProperty> readOnlyProperties = new ArrayList<>();
	
}
