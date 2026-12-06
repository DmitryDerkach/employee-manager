package dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import model.Interaction;
import model.InteractionType;

import java.time.LocalDate;

/* Описание (2026): Тело запроса POST /contacts/{id}/interactions — тип, дата и заметка. Не сущность Interaction
 * (SonarCloud S4684): контакт записи задаётся только адресом запроса, а не полем JSON. Неизменяемый, как
 * ContactRequest. */
public final class InteractionRequest {

    private final InteractionType type;
    private final LocalDate happenedOn;
    private final String note;

    @JsonCreator
    public InteractionRequest(@JsonProperty("type") InteractionType type,
                              @JsonProperty("happenedOn") @JsonFormat(pattern = "yyyy-MM-dd") LocalDate happenedOn,
                              @JsonProperty("note") String note) {
        this.type = type;
        this.happenedOn = happenedOn;
        this.note = note;
    }

    // a new, not yet saved Interaction; the service attaches it to the contact and checks it
    public Interaction toEntity() {
        return new Interaction(type, happenedOn, note);
    }
}
