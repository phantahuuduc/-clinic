package vn.songtu.clinic.application.patient.in;

import java.time.Instant;
import java.util.List;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.domain.patient.AllergyStatus;
import vn.songtu.clinic.domain.patient.PatientForm;
import vn.songtu.clinic.domain.patient.Relation;

/** HS-01, HS-02, HS-04. */
public interface PatientUseCases {

    /** @param acceptDuplicate người dùng đã xem cảnh báo trùng và vẫn muốn thêm */
    record AddProfile(PatientForm form, Relation relation, boolean consent, boolean childAsked, boolean acceptDuplicate) { }

    record MedicalNotes(AllergyStatus allergyStatus, List<PatientViews.Allergy> allergies, String chronicNotes) { }

    record LinkCode(String code, Instant expiresAt) { }

    record DeskPatient(PatientForm form, boolean consent, boolean childAsked, boolean acceptDuplicate) { }

    List<PatientViews.Profile> mine(Actor actor);

    PatientViews.Profile add(Actor actor, AddProfile command);

    PatientViews.Profile update(Actor actor, String patientId, PatientForm form);

    PatientViews.Profile updateMedical(Actor actor, String patientId, MedicalNotes notes);

    void hide(Actor actor, String patientId);

    PatientViews.Profile changeConsent(Actor actor, String patientId, boolean granted);

    LinkCode createLinkCode(Actor actor);

    List<PatientViews.DeskProfile> search(Actor actor, String query);

    PatientViews.DeskProfile register(Actor actor, DeskPatient command);

    PatientViews.DeskProfile updateAtDesk(Actor actor, String patientId, PatientForm form);

    PatientViews.DeskProfile link(Actor actor, String patientId, String code);
}
