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

import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.GetDocumentMetadataDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.IniAuditsDto;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.JWTPayloadDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.DeleteRequestDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.IniMetadataUpdateOscuramentoReqDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.IniMetadataUpdateReqDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.IniReferenceRequestDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request.MergedMetadatiRequestDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.GetMergedMetadatiDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.IniReferenceResponseDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.IniTraceResponseDTO;

public interface IIniClient {
	
	IniTraceResponseDTO delete(DeleteRequestDTO iniReq);
	
	IniTraceResponseDTO update(IniMetadataUpdateReqDTO request,boolean callUpdateV2);

	IniTraceResponseDTO updateOscuramentoCatena(IniMetadataUpdateOscuramentoReqDTO request);

	IniReferenceResponseDTO reference(IniReferenceRequestDTO iniReferenceRequestDTO, String workflowInstanceId);

	GetMergedMetadatiDTO metadata(MergedMetadatiRequestDTO request);
	
	IniAuditsDto callSearchEventByWorkflowInstanceId(String workflowInstanceId);

	/**
	 * Chiama POST /v1/get-document-metadata/{idDoc} su ini-client.
	 * Restituisce il RegistryObjectList XML (marshallResponse) del documento esistente,
	 * eseguendo una ITI-18 LeafClass. Usato da Replace e Delete per leggere UUID,
	 * documentType, authorInstitution, administrativeRequest e slot EDSpublished.
	 */
	GetDocumentMetadataDTO documentMetadata(IniReferenceRequestDTO request, String workflowInstanceId);

	/**
	 * Chiama PUT /v1/ini-update-eds-published/{idDoc} su ini-client: ITI-57 che modifica solo il metadato
	 * urn:ita:fse:2025:EDSpublished. Un rifiuto di INI arriva come esito=false con il messaggio di INI.
	 */
	IniTraceResponseDTO updateEdsPublished(String idDoc, JWTPayloadDTO token, String workflowInstanceId, String edsPublished);

}
