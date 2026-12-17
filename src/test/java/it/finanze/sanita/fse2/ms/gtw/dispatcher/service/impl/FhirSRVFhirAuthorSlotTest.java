package it.finanze.sanita.fse2.ms.gtw.dispatcher.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.lang.reflect.Method;

import org.junit.jupiter.api.Test;

import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.AuthorSlotDTO;

class FhirSRVFhirAuthorSlotTest {

	private static final String CF_SYSTEM = "http://hl7.it/fhir/itcore/CodeSystem/cs-codicefiscale";

	private static AuthorSlotDTO build(String bundle) throws Exception {
		Method m = FhirSRV.class.getDeclaredMethod("buildAuthorSlotDTOFromFhir", String.class, String.class, String.class);
		m.setAccessible(true);
		return (AuthorSlotDTO) m.invoke(null, "INST", "ROLE", bundle);
	}

	private static String entry(String fullUrl, String resource) {
		return "{\"fullUrl\":\"" + fullUrl + "\",\"resource\":" + resource + "}";
	}

	private static String bundle(String authorRef, String... entries) {
		String composition = entry("urn:uuid:comp",
				"{\"resourceType\":\"Composition\",\"author\":[{\"reference\":\"" + authorRef + "\"}]}");
		return "{\"resourceType\":\"Bundle\",\"type\":\"document\",\"entry\":[" + composition + ","
				+ String.join(",", entries) + "]}";
	}

	@Test
	void usesTheReferencedAuthorNotTheFirstPractitioner() throws Exception {
		String other = entry("urn:uuid:p1", "{\"resourceType\":\"Practitioner\",\"identifier\":[{\"system\":\"" + CF_SYSTEM + "\",\"value\":\"MDCPRV80A01H501G\"}]}");
		String author = entry("urn:uuid:p2", "{\"resourceType\":\"Practitioner\",\"identifier\":[{\"system\":\"" + CF_SYSTEM + "\",\"value\":\"CTRMNN75E42H501H\"}]}");
		AuthorSlotDTO out = build(bundle("urn:uuid:p2", other, author));
		assertEquals("CTRMNN75E42H501H^^^^^^^^&2.16.840.1.113883.2.9.4.3.2&ISO", out.getAuthor());
		assertEquals("INST", out.getAuthorInstitution());
		assertEquals("ROLE", out.getAuthorRole());
	}

	@Test
	void usesIdentifierOfAnyReferencedResourceType() throws Exception {
		String role = entry("urn:uuid:r1", "{\"resourceType\":\"PractitionerRole\",\"identifier\":[{\"system\":\"urn:oid:1.2.3\",\"value\":\"ROLE-42\"}]}");
		assertEquals("ROLE-42^^^^^^^^&1.2.3&ISO", build(bundle("urn:uuid:r1", role)).getAuthor());
	}

	@Test
	void practitionerRoleWithoutIdentifierUsesLinkedPractitioner() throws Exception {
		// Shape produced by the CDA transformation: PractitionerRole without identifier, CF on the Practitioner
		String role = entry("https://example/PractitionerRole/r1", "{\"resourceType\":\"PractitionerRole\",\"id\":\"r1\","
				+ "\"practitioner\":{\"reference\":\"https://example/Practitioner/p1\"}}");
		String practitioner = entry("https://example/Practitioner/p1", "{\"resourceType\":\"Practitioner\",\"id\":\"p1\","
				+ "\"identifier\":[{\"system\":\"urn:oid:2.16.840.1.113883.2.9.4.3.2\",\"value\":\"PROVAX00X00X000Y\"}]}");
		assertEquals("PROVAX00X00X000Y^^^^^^^^&2.16.840.1.113883.2.9.4.3.2&ISO",
				build(bundle("https://example/PractitionerRole/r1", role, practitioner)).getAuthor());
	}

	@Test
	void prefersFiscalCodeOverOtherOidIdentifiers() throws Exception {
		String author = entry("urn:uuid:p1", "{\"resourceType\":\"Practitioner\",\"identifier\":["
				+ "{\"system\":\"urn:oid:1.2.3\",\"value\":\"ANA-1\"},"
				+ "{\"system\":\"" + CF_SYSTEM + "\",\"value\":\"CTRMNN75E42H501H\"}]}");
		assertEquals("CTRMNN75E42H501H^^^^^^^^&2.16.840.1.113883.2.9.4.3.2&ISO", build(bundle("urn:uuid:p1", author)).getAuthor());
	}

	@Test
	void resolvesRelativeReference() throws Exception {
		String author = entry("https://example/Practitioner/abc", "{\"resourceType\":\"Practitioner\",\"id\":\"abc\",\"identifier\":[{\"system\":\"" + CF_SYSTEM + "\",\"value\":\"CTRMNN75E42H501H\"}]}");
		assertEquals("CTRMNN75E42H501H^^^^^^^^&2.16.840.1.113883.2.9.4.3.2&ISO", build(bundle("Practitioner/abc", author)).getAuthor());
	}

	private static String bundleWithAuthors(String authorsJson, String... entries) {
		String composition = entry("urn:uuid:comp", "{\"resourceType\":\"Composition\",\"author\":" + authorsJson + "}");
		return "{\"resourceType\":\"Bundle\",\"type\":\"document\",\"entry\":[" + composition
				+ (entries.length == 0 ? "" : "," + String.join(",", entries)) + "]}";
	}

	@Test
	void authorExpressedOnlyByIdentifier() throws Exception {
		// R4: author.reference is 0..1, the author can be given as a logical identifier only
		String authors = "[{\"identifier\":{\"system\":\"" + CF_SYSTEM + "\",\"value\":\"CTRMNN75E42H501H\"},\"display\":\"Dott. Rossi\"}]";
		assertEquals("CTRMNN75E42H501H^^^^^^^^&2.16.840.1.113883.2.9.4.3.2&ISO", build(bundleWithAuthors(authors)).getAuthor());
	}

	@Test
	void unresolvableReferenceFallsBackToAuthorIdentifier() throws Exception {
		String authors = "[{\"reference\":\"https://external.example/Practitioner/1\","
				+ "\"identifier\":{\"system\":\"urn:oid:1.2.3\",\"value\":\"EXT-1\"}}]";
		assertEquals("EXT-1^^^^^^^^&1.2.3&ISO", build(bundleWithAuthors(authors)).getAuthor());
	}

	@Test
	void scansAllAuthorsUntilOneHasUsableIdentifier() throws Exception {
		String device = entry("urn:uuid:d1", "{\"resourceType\":\"Device\",\"identifier\":[{\"system\":\"http://example/serial\",\"value\":\"SN1\"}]}");
		String practitioner = entry("urn:uuid:p1", "{\"resourceType\":\"Practitioner\",\"identifier\":[{\"system\":\"" + CF_SYSTEM + "\",\"value\":\"CTRMNN75E42H501H\"}]}");
		String authors = "[{\"display\":\"Sistema\"},{\"reference\":\"urn:uuid:d1\"},{\"reference\":\"urn:uuid:p1\"}]";
		assertEquals("CTRMNN75E42H501H^^^^^^^^&2.16.840.1.113883.2.9.4.3.2&ISO", build(bundleWithAuthors(authors, device, practitioner)).getAuthor());
	}

	@Test
	void displayOnlyAuthorLeavesAuthorPersonEmptyWithoutRejecting() throws Exception {
		AuthorSlotDTO out = build(bundleWithAuthors("[{\"display\":\"Dott. Rossi\"}]"));
		assertNull(out.getAuthor());
		assertEquals("INST", out.getAuthorInstitution());
		assertEquals("ROLE", out.getAuthorRole());
	}

	@Test
	void organizationAuthorUsesVatNumberOid() throws Exception {
		String org = entry("urn:uuid:o1", "{\"resourceType\":\"Organization\",\"identifier\":[{\"system\":\"" + CF_SYSTEM + "\",\"value\":\"01234567890\"}]}");
		assertEquals("01234567890^^^^^^^^&2.16.840.1.113883.2.9.6.3.2&ISO", build(bundle("urn:uuid:o1", org)).getAuthor());
	}

	@Test
	void leavesAuthorEmptyWhenNotResolvableOrWithoutUsableIdentifier() throws Exception {
		String practitioner = entry("urn:uuid:p1", "{\"resourceType\":\"Practitioner\",\"identifier\":[{\"system\":\"" + CF_SYSTEM + "\",\"value\":\"MDCPRV80A01H501G\"}]}");
		assertNull(build(bundle("urn:uuid:missing", practitioner)).getAuthor());

		String noOid = entry("urn:uuid:p2", "{\"resourceType\":\"Practitioner\",\"identifier\":[{\"system\":\"http://example/local\",\"value\":\"X1\"}]}");
		assertNull(build(bundle("urn:uuid:p2", noOid)).getAuthor());

		String noIdentifier = entry("urn:uuid:o1", "{\"resourceType\":\"Organization\",\"name\":\"ASL\"}");
		AuthorSlotDTO out = build(bundle("urn:uuid:o1", noIdentifier));
		assertNull(out.getAuthor());
		assertEquals("ROLE", out.getAuthorRole());
	}
}
