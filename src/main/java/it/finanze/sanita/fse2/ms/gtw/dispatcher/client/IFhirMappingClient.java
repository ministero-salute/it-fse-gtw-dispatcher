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
package it.finanze.sanita.fse2.ms.gtw.dispatcher.client;

import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.FhirDocumentDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.FhirResourceDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.UpdateDocumentReferenceRequestDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.client.FhirValidationDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.client.TransformResDTO;
import jakarta.servlet.http.HttpServletRequest;

public interface IFhirMappingClient {

	TransformResDTO callConvertCdaInBundle(FhirResourceDTO resourceDTO);
	TransformResDTO updateDocumentReferenceClient(UpdateDocumentReferenceRequestDTO updateDto);
    TransformResDTO addDocumentReferenceToBundle(FhirDocumentDTO fhirDocumentDTO);
    TransformResDTO callConvertDocumentInTransaction(FhirDocumentDTO documentDTO);

    /**
     * Validates a FHIR bundle against normative R4 and traversability only (no IG profiles).
     */
    FhirValidationDTO validateBundleR4(FhirDocumentDTO documentDTO);
}
