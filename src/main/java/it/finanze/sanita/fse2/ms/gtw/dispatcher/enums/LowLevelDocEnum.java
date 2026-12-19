/*
 * SPDX-License-Identifier: AGPL-3.0-or-later
 * 
 * Copyright (C) 2023 Ministero della Salute
 * 
 * This program is free software: you can redistribute it and/or modify it under the terms of the GNU Affero General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU Affero General Public License for more details.
 * 
 * You should have received a copy of the GNU Affero General Public License along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package it.finanze.sanita.fse2.ms.gtw.dispatcher.enums;
import java.util.Arrays;
import java.util.Map;

import lombok.Getter;

@Getter
public enum LowLevelDocEnum {
	
	TXT("TXT", "TXT"),
	PDF("PDF", "PDF"),
	SCAN("ScanDocument", "Scansione Documento Cartaceo"),
	FHIR_TACCUINO("FHIRDocumentTaccuino", "Documento on-demand contenente i dati di Taccuino"),
	EROGATO_SISTEMATS("SistemaTS-Prestazione","Erogato Sistema TS"),
	EROGATO_SISTEMATS_FARMACEUTICA("2.16.840.1.113883.2.9.10.1.13.1.1", "Erogato Sistema TS farmaceutica"),
	EROGATO_SISTEMATS_SPECIALISTICA("2.16.840.1.113883.2.9.10.1.13.1.2", "Erogato Sistema TS specialistica"),
	PRESCRIZIONE_SISTEMATS("SistemaTS-Prescrizione", "Prescrizione Sistema TS"),
	PRESCRIZIONE_FARMACEUTICA_SISTEMATS("2.16.840.1.113883.2.9.10.1.2.1", "Prescrizione farmaceutica Sistema TS"),
	PRESCRIZIONE_SPECIALISTICA_SISTEMATS("2.16.840.1.113883.2.9.10.1.2.2", "Prescrizione specialistica Sistema TS"),
	ESENZIONE_REDDITO_SISTEMATS("SistemaTS-Esenzione", "Esenzione da reddito Sistema TS"),
	PRESCRIZIONE("2.16.840.1.113883.2.9.10.1.2" , "Prescrizione"),
	REFERTO_LABORATORIO("2.16.840.1.113883.2.9.10.1.1", "Referto di Laboratorio"),
	PROFILO_SANITARIO_SINTETICO("2.16.840.1.113883.2.9.10.1.4.1.1", "Profilo Sanitario Sintetico"),
	LETTERA_DIMISSIONE_OSPEDALIERA("2.16.840.1.113883.2.9.10.1.5", "Lettera di Dimissione Ospedaliera"),
	REFERTO_RADIOLOGIA("2.16.840.1.113883.2.9.10.1.7.1", "Referto di Radiologia"),
	PIANO_TERAPEUTICO("2.16.840.1.113883.2.9.4.3.14", "Piano Terapeutico"),
	SCHEDA_SINGOLA_VACCINAZIONE("2.16.840.1.113883.2.9.10.1.11.1.1", "Scheda della singola Vaccinazione"),
	CERTIFICATO_VACCINALE("2.16.840.1.113883.2.9.10.1.11.1.2", "Certificato Vaccinale"),
	VERBALE_PRONTO_SOCCORSO("2.16.840.1.113883.2.9.10.1.6.1", "Verbale di Pronto Soccorso"),
	REFERTO_SPECIALISTICA_AMBULATORIALE("2.16.840.1.113883.2.9.10.1.9.1", "Referto di Specialistica Ambulatoriale"),
	DOCUMENTO_GENERICO("2.16.840.1.113883.2.9.10.1.12.1", "Documento generico"),
	REFERTO_DI_ANATOMIA_PATOLOGICA("2.16.840.1.113883.2.9.10.1.8.1", "Referto di Anatomia Patologica"),
	EROGAZIONE_FARMACEUTICA_NON_SSN("2.16.840.1.113883.2.9.10.1.13.2.1", "Erogazione Farmaceutica non a carico SSN"),
	PRESCRIZIONE_FARMACEUTICA_NON_SSN("2.16.840.1.113883.2.9.10.1.3.1", "Prescrizione Farmaceutica non a carico SSN"),
	LETTERA_INVITO_VACCINAZIONE("2.16.840.1.113883.2.9.10.1.15.1", "Lettera di invito per Vaccinazione"),
	LETTERA_INVITO_SCREENING("2.16.840.1.113883.2.9.10.1.14.1", "Lettera di invito per screening o ad altri percorsi di prevenzione"),
	REFERTO_TELEVISITA("2.16.840.1.113883.2.9.10.1.16.1.1", "Referto di Televisita"),
	RELAZIONE_FINALE_TELEMONITORAGGIO("2.16.840.1.113883.2.9.10.1.16.3.1", "Relazione finale di telemonitoraggio"),
	RELAZIONE_FINALE_TELEASSISTENZA("2.16.840.1.113883.2.9.10.1.16.4.1", "Relazione finale di teleassistenza"),
	RELAZIONE_TELECONSULTO("2.16.840.1.113883.2.9.10.1.16.2.1", "Relazione di teleconsulto"),
	CARTELLA_CLINICA("2.16.840.1.113883.2.9.10.1.18.1", "Cartella Clinica"),
	TESSERA_PORTATORE_IMPIANTO("2.16.840.1.113883.2.9.10.1.17.1", "Tessera portatore di impianto"),
	FHIR_TELEVISITA("FHIRDocumentTelevisita", "Bundle contenente i dati FHIR relativi al Referto di Televisita"),
	FHIR_TELECONSULTO("FHIRDocumentTeleconsulto", "Bundle contenente i dati FHIR relativi alla Relazione collaborativa di Teleconsulto"),
	FHIR_TELEMONITORAGGIO("FHIRDocumentTelemonitoraggio", "Bundle contenente i dati FHIR relativi alla Relazione Finale di Telemonitoraggio"),
	FHIR_TELEASSISTENZA("FHIRDocumentTeleassistenza", "Bundle contenente i dati FHIR relativi alla Relazione Finale di Teleassistenza");
	
	
	

	private String code;
	private String description;

	private LowLevelDocEnum(String inCode, String inDescription) {
		code = inCode;
		description = inDescription;
	}
	
	public static LowLevelDocEnum fromCode(String code) {
        if (code == null) {
            return null;
        }
        return Arrays.stream(LowLevelDocEnum.values())
                .filter(e -> e.getCode().equalsIgnoreCase(code))
                .findFirst()
                .orElse(null);
    }

	/**
	 * Mapping tra il profilo FHIR (canonical URL in meta.profile di Bundle/Composition)
	 * e il formatCode previsto dall'Affinity Domain. I profili qui elencati sono quelli gestiti dal gateway:
	 * i bundle che ne dichiarano uno sono validati dal fhir-validator contro l'IG corrispondente.
	 * Aggiungere qui i profili delle nuove tipologie documentali FHIR.
	 * <p>
	 * IG Telemonitoraggio (http://hl7.it/fhir/telemonitoraggio, 0.1.0): tutti i suoi documenti sono associati a
	 * {@link #FHIR_TELEMONITORAGGIO}, assumendo che il formatCode FHIRDocumentTelemonitoraggio dell'AD 2.6.4
	 * copra tutti i documenti di telemonitoraggio (assunzione da confermare con gli SME).
	 * <p>
	 * IG Televisita (http://hl7.it/fhir/televisita, 0.2.0): il Referto di Televisita (typeCode 75496-0) è associato a
	 * {@link #FHIR_TELEVISITA}. Il profilo prevale sul typeCode (vedi FhirSRV), perché il 75496-0 è anche in TYPE_CODE_MAP
	 * con il templateId del CDA di televisita.
	 */
	private static final Map<String, LowLevelDocEnum> FHIR_PROFILE_MAP = Map.ofEntries(
			Map.entry("http://hl7.it/fhir/lab-report/StructureDefinition/bundle-it-lab", REFERTO_LABORATORIO),
			Map.entry("http://hl7.it/fhir/lab-report/StructureDefinition/composition-it-lab", REFERTO_LABORATORIO),
			Map.entry("http://hl7.it/fhir/telemonitoraggio/StructureDefinition/BundlePianoTM", FHIR_TELEMONITORAGGIO),
			Map.entry("http://hl7.it/fhir/telemonitoraggio/StructureDefinition/CompositionPianoTM", FHIR_TELEMONITORAGGIO),
			Map.entry("http://hl7.it/fhir/telemonitoraggio/StructureDefinition/BundleRelazioneFinaleTM", FHIR_TELEMONITORAGGIO),
			Map.entry("http://hl7.it/fhir/telemonitoraggio/StructureDefinition/CompositionRelazioneFinaleTelemonitoraggio", FHIR_TELEMONITORAGGIO),
			Map.entry("http://hl7.it/fhir/telemonitoraggio/StructureDefinition/BundleReportRilevazioniTM", FHIR_TELEMONITORAGGIO),
			Map.entry("http://hl7.it/fhir/telemonitoraggio/StructureDefinition/CompositionReportRilevazioneTM", FHIR_TELEMONITORAGGIO),
			Map.entry("http://hl7.it/fhir/telemonitoraggio/StructureDefinition/BundleTesserinoDispositiviTM", FHIR_TELEMONITORAGGIO),
			Map.entry("http://hl7.it/fhir/telemonitoraggio/StructureDefinition/CompositionTesserinoDispositiviTM", FHIR_TELEMONITORAGGIO),
			Map.entry("http://hl7.it/fhir/televisita/StructureDefinition/BundleRefertodiTelevisita", FHIR_TELEVISITA),
			Map.entry("http://hl7.it/fhir/televisita/StructureDefinition/BundleRefertoDiTelevisitaTransaction", FHIR_TELEVISITA),
			Map.entry("http://hl7.it/fhir/televisita/StructureDefinition/CompositionRefertoTelevisita", FHIR_TELEVISITA));

	/**
	 * Restituisce il formatCode associato al profilo FHIR, ignorando l'eventuale versione ("|x.y").
	 *
	 * @param profile canonical URL del profilo
	 * @return l'enum corrispondente o {@code null} se il profilo non è mappato
	 */
	/**
	 * The AD 2.6.4 formatCode value set has no code for direct FHIR documents of these types,
	 * so the formatCode of the equivalent CDA template is used. Only unambiguous typeCodes
	 * (one CDA template per document type) are mapped.
	 */
	private static final Map<String, LowLevelDocEnum> TYPE_CODE_MAP = Map.ofEntries(
			Map.entry("11502-2", REFERTO_LABORATORIO),
			Map.entry("68604-8", REFERTO_RADIOLOGIA),
			Map.entry("34105-7", LETTERA_DIMISSIONE_OSPEDALIERA),
			Map.entry("59258-4", VERBALE_PRONTO_SOCCORSO),
			Map.entry("60591-5", PROFILO_SANITARIO_SINTETICO),
			Map.entry("11488-4", REFERTO_SPECIALISTICA_AMBULATORIALE),
			Map.entry("11526-1", REFERTO_DI_ANATOMIA_PATOLOGICA),
			Map.entry("18776-5", PIANO_TERAPEUTICO),
			Map.entry("87273-9", SCHEDA_SINGOLA_VACCINAZIONE),
			Map.entry("82593-5", CERTIFICATO_VACCINALE),
			Map.entry("111490-9", LETTERA_INVITO_VACCINAZIONE),
			Map.entry("108276-7", LETTERA_INVITO_SCREENING),
			Map.entry("75496-0", REFERTO_TELEVISITA),
			Map.entry("85208-7", RELAZIONE_TELECONSULTO),
			Map.entry("100971-1", CARTELLA_CLINICA),
			Map.entry("101881-1", TESSERA_PORTATORE_IMPIANTO));

	/**
	 * Returns the CDA-equivalent formatCode for a LOINC typeCode, or {@code null} when the typeCode
	 * has no single CDA template.
	 */
	public static LowLevelDocEnum fromTypeCode(String typeCode) {
		if (typeCode == null || typeCode.isBlank()) {
			return null;
		}
		return TYPE_CODE_MAP.get(typeCode.trim());
	}

	/**
	 * True when the profile is one of the IG profiles managed by the gateway (FHIR_PROFILE_MAP), i.e. the
	 * bundle must be validated by the fhir-validator against the corresponding Implementation Guide.
	 */
	public static boolean isManagedFhirProfile(String profile) {
		return fromFhirProfile(profile) != null;
	}

	public static LowLevelDocEnum fromFhirProfile(String profile) {
		if (profile == null || profile.isBlank()) {
			return null;
		}
		return FHIR_PROFILE_MAP.get(canonicalProfile(profile));
	}

	/** Canonical URL of a profile, without the optional version ("|x.y"). */
	private static String canonicalProfile(String profile) {
		if (profile == null) {
			return null;
		}
		String canonical = profile.trim();
		int versionSeparator = canonical.indexOf('|');
		return versionSeparator >= 0 ? canonical.substring(0, versionSeparator) : canonical;
	}

}