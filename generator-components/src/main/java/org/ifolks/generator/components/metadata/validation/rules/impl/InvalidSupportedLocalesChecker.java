package org.ifolks.generator.components.metadata.validation.rules.impl;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import org.ifolks.generator.components.metadata.validation.rules.ProjectMetaDataRuleChecker;
import org.ifolks.generator.model.metadata.LocaleMetaData;
import org.ifolks.generator.model.metadata.ProjectMetaData;
import org.ifolks.generator.model.metadata.SupportedLocalesMetaData;
import org.ifolks.generator.model.metadata.validation.ProjectValidationReport;

public class InvalidSupportedLocalesChecker implements ProjectMetaDataRuleChecker {

	private static final Pattern LOCALE_CODE_PATTERN = Pattern.compile("^[a-z]{2}_[A-Z]{2}$");

	@Override
	public ProjectValidationReport checkRules(ProjectMetaData project, ProjectValidationReport report) {

		SupportedLocalesMetaData supportedLocales = project.getSupportedLocales();
		if (supportedLocales == null) {
			return report;
		}

		List<LocaleMetaData> locales = supportedLocales.getLocales();
		if (locales == null || locales.isEmpty()) {
			report.addError(null, null, "Element <supportedLocales> must declare at least one <locale> entry");
			return report;
		}

		Set<String> declaredCodes = new HashSet<>();
		for (LocaleMetaData locale : locales) {
			String rawCode = locale.getCode();
			if (rawCode == null || rawCode.trim().isEmpty()) {
				report.addError(null, null, "Locale code cannot be blank in <supportedLocales>");
				continue;
			}

			String code = rawCode.trim();
			if (!LOCALE_CODE_PATTERN.matcher(code).matches()) {
				report.addError(null, null, "Invalid locale code '" + code
						+ "' in <supportedLocales>: must strictly follow POSIX regional format ll_CC (e.g. en_US, fr_FR)");
			}

			if (!declaredCodes.add(code)) {
				report.addError(null, null, "Duplicate locale code '" + code + "' in <supportedLocales>");
			}
		}

		String rawDefault = supportedLocales.getDefaultLocale();
		if (rawDefault != null && !rawDefault.trim().isEmpty()) {
			String defaultLocale = rawDefault.trim();
			if (!LOCALE_CODE_PATTERN.matcher(defaultLocale).matches()) {
				report.addError(null, null, "Invalid defaultLocale '" + defaultLocale
						+ "' in <supportedLocales>: must strictly follow POSIX regional format ll_CC (e.g. en_US, fr_FR)");
			} else if (!declaredCodes.contains(defaultLocale)) {
				report.addError(null, null, "defaultLocale '" + defaultLocale
						+ "' must match one of the declared <locale> codes in <supportedLocales>");
			}
		}

		return report;
	}
}
