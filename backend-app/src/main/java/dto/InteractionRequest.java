package dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import model.Interaction;
import model.InteractionType;

import java.time.LocalDate;

/* Описание (2026): Тело запроса POST /contacts/{id}/interactions — тип, дата и заметка. Не сущность Interaction
 * (SonarCloud S4684): контакт записи задаётся только адресом запроса, а не полем JSON. */
public class InteractionRequest {

    private InteractionType type;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate happenedOn;

    private String note;

    // a new, not yet saved Interaction; the service attaches it to the contact and checks it
    public Interaction toEntity() {
        return new Interaction(type, happenedOn, note);
    }

    public InteractionType getType() {
        return type;
    }

    public void setType(InteractionType type) {
        this.type = type;
    }

    public LocalDate getHappenedOn() {
        return happenedOn;
    }

    public void setHappenedOn(LocalDate happenedOn) {
        this.happenedOn = happenedOn;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}
