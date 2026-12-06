package com.example.api.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/* Описание (2026): Запись журнала общения со стороны тестов: тип (CALL, MESSAGE, MEETING, OTHER), дата
 * "yyyy-MM-dd" и заметка. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class InteractionDto {
    private Long id;
    private String type;
    private String happenedOn;
    private String note;
}
