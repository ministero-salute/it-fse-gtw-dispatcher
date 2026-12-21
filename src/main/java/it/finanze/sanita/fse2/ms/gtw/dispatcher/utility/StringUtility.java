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

import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Base64;
import java.util.TimeZone;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.apache.commons.codec.binary.Hex;

import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.google.gson.Gson;

import it.finanze.sanita.fse2.ms.gtw.dispatcher.config.Constants;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.dto.response.ErrorResponseDTO;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.ErrorInstanceEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.enums.RestExecutionResultEnum;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.exceptions.BusinessException;
import it.finanze.sanita.fse2.ms.gtw.dispatcher.exceptions.ValidationException;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public final class StringUtility {

	private static final String ERROR_MSG = "Errore in fase di calcolo sha";

	/** Scheme and authority (userinfo, host and port) of a URL: {@code scheme://} and everything after it up to the path, query or a delimiter. */
	private static final Pattern URL_SCHEME_AUTHORITY = Pattern
			.compile("[a-zA-Z][a-zA-Z0-9+.\\-]*://[^/?#\\s\"'\\\\<>]+");

	/** Cluster-internal hosts (*.svc, *.svc.cluster.local, optional port) or IPv4:port mentioned without a scheme. */
	private static final Pattern BARE_INTERNAL_HOST = Pattern.compile(
			"(?<![\\w.\\-])(?:[a-zA-Z0-9][a-zA-Z0-9\\-]*(?>\\.[a-zA-Z0-9\\-]+)*\\.svc(?:\\.cluster\\.local)?(?::\\d{1,5})?"
					+ "|(?:\\d{1,3}\\.){3}\\d{1,3}:\\d{1,5})(?![\\w\\-])");

	/**
	 * Private constructor to avoid instantiation.
	 */
	private StringUtility() {
		// Constructor intentionally empty.
	}

	/**
	 * Returns {@code true} if the String passed as parameter is null or empty.
	 * 
	 * @param str	String to validate.
	 * @return		{@code true} if the String passed as parameter is null or empty.
	 */
	public static boolean isNullOrEmpty(final String str) {
		return str == null || str.isEmpty();
	}

	/**
	 * Returns the encoded String of the SHA-256 algorithm represented in base 64.
	 * 
	 * @param objectToEncode String to encode.
	 * @return String Encoded.
	 */
	public static String encodeSHA256(final byte[] objectToEncode) {
		try {
			final MessageDigest digest = MessageDigest.getInstance(Constants.App.SHA_ALGORITHM);
			return Hex.encodeHexString(digest.digest(objectToEncode));
		} catch (final Exception e) {
			log.error(ERROR_MSG, e);
			throw new BusinessException(Constants.App.SHA_ERROR, e);
		}
	}

	/**
	 * Returns the SHA-1 digest as a hexadecimal string for DocumentEntry.hash metadata.
	 * Not intended for authentication or security validation.
	 *
	 * @param objectToEncode Bytes to hash.
	 * @return Hexadecimal SHA-1 digest.
	 */
	public static String encodeSHA1(final byte[] objectToEncode) {
		try {
			// Used only for DocumentEntry.hash metadata interoperability; JWT attachment validation uses SHA-256.
			final MessageDigest digest = MessageDigest.getInstance(Constants.App.SHA1_ALGORITHM); // NOSONAR - SHA-1 is not used for authentication or security validation.
			return Hex.encodeHexString(digest.digest(objectToEncode));
		} catch (final Exception e) {
			log.error(ERROR_MSG, e);
			throw new BusinessException(Constants.App.SHA_ERROR, e);
		}
	}

	/**
	 * Returns the encoded String of the SHA-256 algorithm represented in base 64.
	 * 
	 * @param objectToEncode String to encode.
	 * @return String Encoded.
	 */
	public static String encodeSHA256B64(final String objectToEncode) {
		try {
			final MessageDigest digest = MessageDigest.getInstance(Constants.App.SHA_ALGORITHM);
			final byte[] hash = digest.digest(objectToEncode.getBytes());
			return encodeBase64(hash);
		} catch (final Exception e) {
			log.error(ERROR_MSG, e);
			throw new BusinessException(Constants.App.SHA_ERROR, e);
		}
	}

	/**
	 * Returns the encoded String of the SHA-256 algorithm encoded represented in base hex.
	 * 
	 * @param objectToEncode String to encode.
	 * @return String Encoded.
	 */
	public static String encodeSHA256Hex(final String objectToEncode) {
		try {
			final MessageDigest digest = MessageDigest.getInstance(Constants.App.SHA_ALGORITHM);
			final byte[] hash = digest.digest(objectToEncode.getBytes());
			return encodeHex(hash);
		} catch (final Exception e) {
			log.error(ERROR_MSG, e);
			throw new BusinessException(Constants.App.SHA_ERROR, e);
		}
	}

	/**
	 * Encode in Base64 the byte array passed as parameter.
	 * 
	 * @param input	The byte array to encode.
	 * @return		The encoded byte array to String.
	 */
	public static String encodeBase64(final byte[] input) {
		return Base64.getEncoder().encodeToString(input);
	}

	/**
	 * Encodes the byte array passed as parameter in hexadecimal.
	 * 
	 * @param input	The byte array to encode.
	 * @return		The encoded byte array to String.
	 */
	public static String encodeHex(final byte[] input) {
		return Hex.encodeHexString(input);
	}

	public static String generateUUID() {
		return UUID.randomUUID().toString();
	}

	public static String generateWii() {
		return UUID.randomUUID().toString().replace("-", "").substring(0, 10);
	}


	/**
	 * Transformation from Json to Object.
	 * 
	 * @param <T>	Generic type of return
	 * @param json	json
	 * @param cls	Object class to return
	 * @return		object
	 */
	public static <T> T fromJSON(final String json, final Class<T> cls) {
		return new Gson().fromJson(json, cls);
	}

	/**
	 * Transformation from Object to Json.
	 * 
	 * @param obj	object to transform
	 * @return		json
	 */
	public static String toJSON(final Object obj) {
		return new Gson().toJson(obj);
	}

	/**
	 * Transformation from Object to Json.
	 * 
	 * @param obj	object to transform
	 * @return		json
	 */
	public static String toJSONJackson(final Object obj) {
		String out = "";
		try {
			final ObjectMapper objectMapper = new ObjectMapper(); 
			objectMapper.registerModule(new JavaTimeModule());
			objectMapper.configure(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS, false);
			objectMapper.setDateFormat(new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSZ"));
			objectMapper.setTimeZone(TimeZone.getDefault());
			objectMapper.setSerializationInclusion(Include.NON_NULL);
			out = objectMapper.writeValueAsString(obj);
		} catch(final Exception ex) {
			log.error("Error while running to json jackson");
			throw new BusinessException(ex);
		}
		return out; 
	}

	public static <T> T fromJSONJackson(final String json, final Class<T> clazz) {

		T out = null;

		try {
			final ObjectMapper mapper = new ObjectMapper();
			out = mapper.readValue(json, clazz);
		} catch (UnrecognizedPropertyException ue) {
			final ErrorResponseDTO error = ErrorResponseDTO.builder()
					.type(RestExecutionResultEnum.MANDATORY_ELEMENT_ERROR.getType())
					.title(RestExecutionResultEnum.MANDATORY_ELEMENT_ERROR.getTitle())
					.instance(ErrorInstanceEnum.MISSING_MANDATORY_ELEMENT.getInstance())
					.detail("Parametro non riconosciuto all'interno della request nella conversione di " + clazz.getName())
					.build();

			throw new ValidationException(error);
		} catch (final Exception e) {
			final ErrorResponseDTO error = ErrorResponseDTO.builder()
					.type(RestExecutionResultEnum.MANDATORY_ELEMENT_ERROR.getType())
					.title(RestExecutionResultEnum.MANDATORY_ELEMENT_ERROR.getTitle())
					.instance(ErrorInstanceEnum.MISSING_MANDATORY_ELEMENT.getInstance())
					.detail("Errore durante la conversione da json a oggetto " + clazz.getName())
					.build();

			throw new ValidationException(error);
		}

		return out;
	}

	/**
	 * Removes scheme, host and port from the URLs in the text, keeping path and the rest of the message
	 * ({@code http://cluster.local:8080/v1/x} becomes {@code /v1/x}). Also removes cluster
	 * hosts and {@code IPv4:port} pairs that appear without a scheme.
	 *
	 * @param text	Text that may contain URLs.
	 * @return		The masked text, or the original value if null/empty.
	 */
	public static String maskUrlAuthority(final String text) {
		if (isNullOrEmpty(text)) {
			return text;
		}
		String masked = text;
		if (masked.contains("://")) {
			masked = URL_SCHEME_AUTHORITY.matcher(masked).replaceAll("");
		}
		return BARE_INTERNAL_HOST.matcher(masked).replaceAll("");
	}

	public static String sanitizeMessage(final String message) {
		return message.replace("<script>", "").replace("</script>", "");
	}
	public static String sanitizeSourceId(final String organizationId) {
		String sourceId = organizationId; 
		if(sourceId.startsWith("0")) {
			sourceId = sourceId.substring(1, sourceId.length());
		}
		return sourceId;
	}


    public static String extractHl7TypeCode(String input) {
        if (input == null || input.isBlank()) {
            return null;
        }

        try {
            String cleaned = input.trim()
                    .replace("(", "")
                    .replace(")", "")
                    .replace("'", "");

            String[] parts = cleaned.split("\\^");
            return parts.length > 0 && !parts[0].isBlank() ? parts[0] : null;

        } catch (Exception ex) {
            log.error("Errore durante l'estrazione del code dal jwt", ex);
            throw new BusinessException("Errore durante l'estrazione del code dal jwt", ex);
        }
    }

    public static String mergeWarnings(String... warnings) {

        String merged = Arrays.stream(warnings)
                .filter(warning -> !StringUtility.isNullOrEmpty(warning))
                .distinct()
                .collect(Collectors.joining(", "));

        if (merged.isEmpty()) {
            return null;
        }
        if (merged.length() > Constants.App.MAX_SIZE_WARNING) {
            return merged.substring(0, Constants.App.MAX_SIZE_WARNING - 3) + "...";
        }
        return merged;
    }

}
