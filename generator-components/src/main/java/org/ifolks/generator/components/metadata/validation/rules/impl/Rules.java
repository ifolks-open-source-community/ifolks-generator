package org.ifolks.generator.components.metadata.validation.rules.impl;

import org.ifolks.generator.components.metadata.validation.rules.ProjectMetaDataRuleChecker;

public enum Rules {

	NO_DUPLICATE_TABLE(NoDuplicateTableChecker.class),
	INVALID_REFERENCE_TABLE(InvalidReferenceTableChecker.class),
	INVALID_CARDINALITY_CHECKER(InvalidCardinalityChecker.class),
	ZERO_CARDINALITY_REFERENCE_TABLE_CHECKER(ZeroCardinalityReferenceTableChecker.class),
	INVALID_ID_TYPE_CHECKER(InvalidIdTypeChecker.class),
	SELECTION_CARDINALITY_CHECKER(SelectionCardinalityChecker.class),
	SELECTION_LABEL_UNIQUENESS_CHECKER(SelectionLabelUniquenessChecker.class),
	INVALID_TEXT_CONSTRAINT_CHECKER(InvalidTextConstraintChecker.class),
	REDUNDANT_UNIQUE_CONSTRAINT_CHECKER(RedundantUniqueConstraintChecker.class),
	INVALID_ENUMERATION_CHECKER(InvalidEnumerationChecker.class),
	INVALID_ENUM_COLUMN_CHECKER(InvalidEnumColumnChecker.class),
	INVALID_SUPPORTED_LOCALES_CHECKER(InvalidSupportedLocalesChecker.class);
	
	private Class<? extends ProjectMetaDataRuleChecker> checkerClass; 
	
	private Rules(Class<? extends ProjectMetaDataRuleChecker> checkerClass) {
		this.checkerClass = checkerClass;
	}

	public Class<? extends ProjectMetaDataRuleChecker> getCheckerClass() {
		return checkerClass;
	}
}
