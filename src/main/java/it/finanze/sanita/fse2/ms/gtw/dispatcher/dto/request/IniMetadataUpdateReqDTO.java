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
package it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.request;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.JWTPayloadDTO;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class IniMetadataUpdateReqDTO {
	
    private String marshallData;
    
    private JWTPayloadDTO token;
    
    private String documentType;
    
    private String workflow_instance_id;
    
    private List<String> administrative_request;
    
    private String author_institution;

    /**
     * Set only on the message published on the INI update retry topic: true when the original
     * update was an ITI-57 (/v2/ini-update), so that the indexer retries it on the same version.
     * Null (and therefore not serialized) in the request sent to ini-client.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean callUpdateV2;

    public IniMetadataUpdateReqDTO(final String marshallData, final JWTPayloadDTO token, final String documentType,
            final String workflow_instance_id, final List<String> administrative_request, final String author_institution) {
        this.marshallData = marshallData;
        this.token = token;
        this.documentType = documentType;
        this.workflow_instance_id = workflow_instance_id;
        this.administrative_request = administrative_request;
        this.author_institution = author_institution;
    }
}
