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
package it.finanze.sanita.fse2.ms.gtw.dispatcher.utility;

import static it.finanze.sanita.fse2.ms.gtw.dispatcher.config.Constants.App.MISSING_DOC_TYPE_PLACEHOLDER;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class CdaUtilityDocumentTypeTest {

    @Test
    @DisplayName("resource_hl7_type nel formato JWT standard -> descrizione DocumentTypeEnum")
    void standardFormat() {
        assertEquals("Lettera di dimissione ospedaliera",
                CdaUtility.getDocumentTypeFromResourceHl7Type("('34105-7^^2.16.840.1.113883.6.1')"));
    }

    @Test
    @DisplayName("resource_hl7_type senza parentesi/apici -> descrizione DocumentTypeEnum")
    void plainFormat() {
        assertEquals("Referto di Laboratorio",
                CdaUtility.getDocumentTypeFromResourceHl7Type("11502-2^^2.16.840.1.113883.6.1"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  ", "('00000-0^^2.16.840.1.113883.6.1')", "^^2.16.840.1.113883.6.1"})
    @DisplayName("resource_hl7_type assente o codice non censito -> placeholder")
    void fallbackToPlaceholder(String input) {
        assertEquals(MISSING_DOC_TYPE_PLACEHOLDER, CdaUtility.getDocumentTypeFromResourceHl7Type(input));
    }
}
