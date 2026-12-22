package org.ifolks.generator.services;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;

import org.ifolks.generator.model.domain.Project;
import org.ifolks.generator.model.domain.business.Bean;
import org.ifolks.generator.model.domain.business.Property;
import org.ifolks.generator.model.domain.ui.ViewProperty;
import org.ifolks.generator.model.metadata.ProjectMetaData;
import org.ifolks.generator.skeletons.core.commands.persistence.BaseRepositoryInterfaceFileWriteCommand;
import org.ifolks.generator.skeletons.core.commands.persistence.SpecificationFileWriteCommand;
import org.ifolks.generator.skeletons.core.commands.services.BaseServiceImplFileWriteCommand;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

@SpringJUnitConfig(ApplicationConfig.class)
public class StaticJpqlRepositoryGenerationTest {

	@Autowired
	private ProjectMetaDataService service;

	@Autowired
	private ProjectLoader loader;

	@Test
	public void testCityRepositoryGeneratesStaticJpqlForNestedCompositeKeyAndParent() throws IOException {
		ProjectMetaData projectMetaData = service.loadProjectMetaData("src/test/resources/projects/success/1");
		Project project = loader.loadProject(projectMetaData);

		Bean cityBean = project.model.findBean("CITY");
		assertNotNull(cityBean);

		String repo = new BaseRepositoryInterfaceFileWriteCommand(cityBean).generateContent();
		String spec = new SpecificationFileWriteCommand(cityBean).generateContent();

		// Pessimistic write lock helper
		assertTrue(repo.contains("@Lock(LockModeType.PESSIMISTIC_WRITE)"), "findByIdForUpdate must declare PESSIMISTIC_WRITE lock");
		assertTrue(repo.contains("@Query(\"SELECT e FROM City e WHERE e.id = :id\")"));
		assertTrue(repo.contains("Optional<City> findByIdForUpdate(@Param(\"id\") Long id);"));

		// loadAll preserves full LEFT JOIN FETCH graph for BasicViewBaseMapper
		assertTrue(repo.contains("@Query(\"SELECT e FROM City e LEFT JOIN FETCH e.region region LEFT JOIN FETCH region.country regionCountry\")"));
		assertTrue(repo.contains("List<City> loadAll();"));

		// loadListFromRegion fetches full chain & filters by non-null parent FK
		assertTrue(repo.contains("@Query(\"SELECT e FROM City e LEFT JOIN FETCH e.region region LEFT JOIN FETCH region.country regionCountry WHERE region.id = :regionId\")"));
		assertTrue(repo.contains("List<City> loadListFromRegion(@Param(\"regionId\") Long regionId);"));

		// countFromRegion avoids unnecessary joins on non-null FK
		assertTrue(repo.contains("@Query(\"SELECT COUNT(e) FROM City e WHERE e.region.id = :regionId\")"));
		assertTrue(repo.contains("Long countFromRegion(@Param(\"regionId\") Long regionId);"));

		// exists uses scalar COUNT without entity hydration
		assertTrue(repo.contains("@Query(\"SELECT CASE WHEN COUNT(e) > 0 THEN true ELSE false END FROM City e LEFT JOIN e.region region LEFT JOIN region.country regionCountry WHERE regionCountry.code = :regionCountryCode AND region.code = :regionCode AND e.code = :code\")"));
		assertTrue(repo.contains("boolean exists(@Param(\"regionCountryCode\") String regionCountryCode, @Param(\"regionCode\") String regionCode, @Param(\"code\") String code);"));

		// find uses LEFT JOIN FETCH for the business key chain
		assertTrue(repo.contains("@Query(\"SELECT e FROM City e LEFT JOIN FETCH e.region region LEFT JOIN FETCH region.country regionCountry WHERE regionCountry.code = :regionCountryCode AND region.code = :regionCode AND e.code = :code\")"));
		assertTrue(repo.contains("Optional<City> find(@Param(\"regionCountryCode\") String regionCountryCode, @Param(\"regionCode\") String regionCode, @Param(\"code\") String code);"));

		// Dynamic methods remain Specification-driven, while filterByKeySpec is removed
		assertTrue(repo.contains("CitySpecification.filterBy(filter)"));
		assertTrue(repo.contains("CitySpecification.filterByRegionSpec(regionId)"));
		assertFalse(repo.contains("filterByKeySpec"), "BaseRepository must no longer delegate find/exists to filterByKeySpec");
		assertFalse(spec.contains("filterByKeySpec"), "Specification must no longer generate filterByKeySpec");
	}

	@Test
	public void testNullableKeyAndParentGenerateNullSafePredicates() throws IOException {
		ProjectMetaData projectMetaData = service.loadProjectMetaData("src/test/resources/projects/success/1");
		Project project = loader.loadProject(projectMetaData);

		Bean regionBean = project.model.findBean("REGION");
		assertNotNull(regionBean);

		// Simulate nullable business key column and nullable parent FK
		ViewProperty codeKey = regionBean.referenceViewProperties.stream()
				.filter(p -> "code".equals(p.name))
				.findFirst()
				.orElseThrow();
		codeKey.nullable = true;

		Property countryProp = regionBean.properties.stream()
				.filter(p -> "country".equals(p.name))
				.findFirst()
				.orElseThrow();
		countryProp.nullable = true;

		String repo = new BaseRepositoryInterfaceFileWriteCommand(regionBean).generateContent();

		assertTrue(repo.contains("((:code IS NULL AND e.code IS NULL) OR e.code = :code)"),
				"Nullable business key column must generate null-safe predicate");
		assertTrue(repo.contains("WHERE (:countryId IS NULL AND country IS NULL) OR country.id = :countryId"),
				"Nullable parent FK must generate null-safe predicate on loadListFrom/countFrom");
	}

	@Test
	public void testOneToManyComponentUsesStaticJpqlParentQueries() throws IOException {
		ProjectMetaData projectMetaData = service.loadProjectMetaData("src/test/resources/projects/success/1");
		Project project = loader.loadProject(projectMetaData);

		Bean calendarBean = project.model.findBean("CALENDAR");
		Bean dayOffBean = project.model.findBean("CALENDAR_DAY_OFF");
		assertNotNull(calendarBean);
		assertNotNull(dayOffBean);

		String dayOffRepo = new BaseRepositoryInterfaceFileWriteCommand(dayOffBean).generateContent();
		String calendarService = new BaseServiceImplFileWriteCommand(calendarBean).generateContent();

		// CalendarDayOff (MANY_TO_ONE_COMPONENT) generates static loadListFromCalendar and countFromCalendar
		assertTrue(dayOffRepo.contains("@Query(\"SELECT e FROM CalendarDayOff e LEFT JOIN FETCH e.calendar calendar WHERE calendar.id = :calendarId\")"));
		assertTrue(dayOffRepo.contains("List<CalendarDayOff> loadListFromCalendar(@Param(\"calendarId\") Long calendarId);"));
		assertTrue(dayOffRepo.contains("@Query(\"SELECT COUNT(e) FROM CalendarDayOff e WHERE e.calendar.id = :calendarId\")"));
		assertTrue(dayOffRepo.contains("Long countFromCalendar(@Param(\"calendarId\") Long calendarId);"));

		// CalendarBaseServiceImpl delegates fixed component loads/counts to the @Query repository methods
		assertTrue(calendarService.contains("this.calendarDayOffRepository.loadListFromCalendar(id)"));
		assertTrue(calendarService.contains("this.calendarDayOffRepository.countFromCalendar(calendarId)"));
	}
}
