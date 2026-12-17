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
package it.finanze.sanita.fse2.ms.gtw.dispatcher.service;

import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.ResourceDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.FhirPublicationReqDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.PublicationCreateReplaceMetadataDTO;

import java.io.IOException;

public interface IFhirSRV {

    ResourceDTO createFhirResources(String cda, String authorRole, PublicationCreateReplaceMetadataDTO requestBody, Integer size, String hash,
            String transformId, String engineId, String organizationId, String authorInstitution, String sha1, String personId);

    /**
     * Builds DocumentEntry, SubmissionSet and DocumentReference for a direct FHIR document.
     * confidentialityCode, authorPerson and referenceIdList are taken from the bundle when it carries a usable
     * value, from the request body otherwise; a missing confidentialityCode or authorPerson is rejected with a
     * {@code ValidationException}.
     */
    ResourceDTO createFhirResourcesFromBundle(String fhirBundleJson, String authorRole, FhirPublicationReqDTO requestBody,
            Integer size, String hash, String organizationId, String authorInstitution, String sha1, String personId);

    ResourceDTO convertDocumentToTransaction(String bundleJson) throws IOException;

}
