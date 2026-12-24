package vn.songtu.clinic.web;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.songtu.clinic.application.patient.in.PatientUseCases;
import vn.songtu.clinic.application.patient.in.PatientUseCases.AddProfile;
import vn.songtu.clinic.application.patient.in.PatientUseCases.DeskPatient;
import vn.songtu.clinic.application.patient.in.PatientUseCases.LinkCode;
import vn.songtu.clinic.application.patient.in.PatientUseCases.MedicalNotes;
import vn.songtu.clinic.application.patient.in.PatientViews.DeskProfile;
import vn.songtu.clinic.application.patient.in.PatientViews.Profile;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.domain.patient.PatientForm;

@RestController
@RequestMapping("/api/v1")
public class PatientController {

    record ConsentBody(boolean granted) { }
    record CodeBody(String code) { }

    private final PatientUseCases patients;

    public PatientController(PatientUseCases patients) { this.patients = patients; }

    @GetMapping("/me/patients")
    public List<Profile> mine(Actor actor) { return patients.mine(actor); }

    @PostMapping("/me/patients")
    @ResponseStatus(HttpStatus.CREATED)
    public Profile add(Actor actor, @RequestBody AddProfile body) { return patients.add(actor, body); }

    @PutMapping("/me/patients/{id}")
    public Profile update(Actor actor, @PathVariable("id") String id, @RequestBody PatientForm body) { return patients.update(actor, id, body); }

    @PutMapping("/me/patients/{id}/medical")
    public Profile medical(Actor actor, @PathVariable("id") String id, @RequestBody MedicalNotes body) { return patients.updateMedical(actor, id, body); }

    @DeleteMapping("/me/patients/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void hide(Actor actor, @PathVariable("id") String id) { patients.hide(actor, id); }

    @PostMapping("/me/patients/{id}/consent")
    public Profile consent(Actor actor, @PathVariable("id") String id, @RequestBody ConsentBody body) { return patients.changeConsent(actor, id, body.granted()); }

    @PostMapping("/me/link-codes")
    @ResponseStatus(HttpStatus.CREATED)
    public LinkCode linkCode(Actor actor) { return patients.createLinkCode(actor); }

    @GetMapping("/desk/patients")
    public List<DeskProfile> search(Actor actor, @RequestParam("q") String q) { return patients.search(actor, q); }

    @PostMapping("/desk/patients")
    @ResponseStatus(HttpStatus.CREATED)
    public DeskProfile register(Actor actor, @RequestBody DeskPatient body) { return patients.register(actor, body); }

    @PutMapping("/desk/patients/{id}")
    public DeskProfile updateAtDesk(Actor actor, @PathVariable("id") String id, @RequestBody PatientForm body) { return patients.updateAtDesk(actor, id, body); }

    @PostMapping("/desk/patients/{id}/link")
    public DeskProfile link(Actor actor, @PathVariable("id") String id, @RequestBody CodeBody body) { return patients.link(actor, id, body.code()); }
}
