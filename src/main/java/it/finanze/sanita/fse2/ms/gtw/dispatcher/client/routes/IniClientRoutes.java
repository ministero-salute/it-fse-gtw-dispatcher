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
package it.finanze.sanita.fse2.ms.gtw.dispatcher.client.routes;

import it.finanze.sanita.fse2.ms.gtw.dispatcher.config.MicroservicesURLCFG;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import static it.finanze.sanita.fse2.ms.gtw.dispatcher.client.routes.base.ClientRoutes.Ini.*;


@Component
public final class IniClientRoutes {

    @Autowired
    private MicroservicesURLCFG microservices;

    public UriComponentsBuilder base() {
    	return UriComponentsBuilder.fromUriString(microservices.getIniClientHost());
    }

    public String identifier() {
        return IDENTIFIER;
    }

    public String microservice() {
        return IDENTIFIER_MS;
    }

    public String delete() {
        return base().pathSegment(API_VERSION, DELETE_PATH).build().toUriString();
    }

    public String update(String apiVersion) {
        return base().pathSegment(apiVersion, UPDATE_PATH).build().toUriString();
    }

    public String updateOscuramentoCatena(String apiVersion) {
        return base().pathSegment(apiVersion, UPDATE_PATH_OSCURAMENTO_CATENA).build().toUriString();
    }

    public String references(String id) {
        return base().pathSegment(API_VERSION, REFERENCE_PATH, id).build().toUriString();
    }

    public String metadata() {
        return base().pathSegment(API_VERSION, METADATA_PATH).build().toUriString();
    }
    
    public String workflowInstanceId() {
        return base().pathSegment(API_VERSION, METADATA_PATH).build().toUriString();
    }

    public String documentMetadata(String id) {
        return base().pathSegment(API_VERSION, GET_DOCUMENT_METADATA_PATH, id).build().toUriString();
    }

    public String updateEdsPublished(String id) {
        return base().pathSegment(API_VERSION, UPDATE_EDS_PUBLISHED_PATH, id).build().toUriString();
    }

}
