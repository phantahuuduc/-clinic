package vn.songtu.clinic.persistence;

import static org.junit.jupiter.api.Assertions.*;
import static vn.songtu.clinic.persistence.World.MONDAY;
import static vn.songtu.clinic.persistence.World.refusal;
import static vn.songtu.clinic.persistence.World.refused;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.songtu.clinic.application.booking.in.BookingUseCases.Book;
import vn.songtu.clinic.application.clinical.in.ClinicalUseCases.PrescriptionForm;
import vn.songtu.clinic.application.clinical.in.ClinicalViews.*;
import vn.songtu.clinic.application.patient.in.PatientUseCases.MedicalNotes;
import vn.songtu.clinic.application.patient.in.PatientViews.Allergy;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.domain.booking.AppointmentStatus;
import vn.songtu.clinic.domain.clinical.DrugLine;
import vn.songtu.clinic.domain.clinical.OrderStatus;
import vn.songtu.clinic.domain.clinical.Vitals;
import vn.songtu.clinic.domain.patient.AllergyStatus;
import vn.songtu.clinic.domain.shared.Ids;

class ClinicalIT {

    private static final byte[] PDF = "%PDF-1.7 ket qua".getBytes();
    private World w;
    private World.Doctor an;
    private World.Doctor binh;
    private Actor ha;
    private String me;

    @BeforeEach
    void start() {
        w = new World();
        an = w.doctor("Đỗ Văn An");
        binh = w.doctor("Lê Thị Bình");
        ha = w.patient("Nguyễn Thu Hà", "0905550118");
        me = w.selfProfile(ha);
        w.shift(an, w.p1, MONDAY, "08:30", "11:30");
        w.clock.at(MONDAY, "08:31");
    }

    private static Notes notes(String diagnosis) { return new Notes(new Vitals(37.5, 80, 120, 80, 98, 18, 160.0), "Ho 3 ngày", "Họng đỏ", diagnosis, "J02", "Uống nhiều nước", null, null); }

    private static DrugLine drug(String name, String ingredient, String override) {
        return new DrugLine(null, name, ingredient, "500 mg", "viên", "Uống", 1, 0, 0, 1, 5, null, "Sau ăn", override);
    }

    private static PrescriptionForm rx(DrugLine... items) { return new PrescriptionForm(List.of(items), false, null, null, null); }

    private Encounter open(String patientId, String service) { return w.clinical.byAppointment(an.actor(), w.inRoom(an, patientId, service, null, null)); }

    private Encounter finish(Encounter e, Notes n) { return w.clinical.complete(an.actor(), e.id(), w.clinical.saveNotes(an.actor(), e.id(), e.version(), n).version()); }

    @Test
    @DisplayName("UC-05, KB-02, KB-06, HS-03: khám, kê đơn, hoàn tất; mọi thứ khóa cùng lúc và bệnh nhân xem được")
    void fullVisit() {
        Encounter e = open(me, w.khamNoi);
        e = w.clinical.saveNotes(an.actor(), e.id(), e.version(), notes("Viêm họng cấp"));
        e = w.clinical.savePrescription(an.actor(), e.id(), rx(drug("Hapacol", "Paracetamol", null)));
        String id = e.id();
        refused("NOT_FOUND", () -> w.clinical.result(ha, id));
        assertTrue(w.clinical.timeline(ha, me).isEmpty(), "chưa hoàn tất thì bệnh nhân chưa thấy");
        e = w.clinical.complete(an.actor(), id, e.version());
        assertEquals(EncounterStatus.COMPLETED, e.status());
        assertEquals("DT-2027-000001", e.prescriptions().getFirst().code());
        assertEquals(AppointmentStatus.COMPLETED, e.appointment().status());
        assertEquals(1, w.count("SELECT COUNT(*) FROM queue_tickets WHERE status = 'DONE'"));
        assertTrue(w.visitLog.contains("completed"));

        assertEquals("Viêm họng cấp", w.clinical.timeline(ha, me).getFirst().diagnosis());
        assertEquals(10, w.clinical.result(ha, id).prescriptions().getFirst().items().getFirst().finalQuantity());
        w.clinical.prescriptionPdf(ha, e.prescriptions().getFirst().id());
        assertEquals("Viêm họng cấp", w.printed.diagnosis());
        w.mails.dispatch();
        assertFalse(w.mailbox.sent.getLast().body().contains("Viêm họng"), "thư không chứa chẩn đoán");
        int version = e.version();
        refused("LOCKED", () -> w.clinical.saveNotes(an.actor(), id, version, notes("Khác")));
        refused("LOCKED", () -> w.clinical.savePrescription(an.actor(), id, rx()));
    }

    @Test
    @DisplayName("KB-06: chưa có chẩn đoán hoặc còn chỉ định treo thì không hoàn tất được")
    void completionGuards() {
        Encounter e = open(me, w.khamNoi);
        refused("INVALID", () -> w.clinical.complete(an.actor(), e.id(), e.version()));
        Encounter withOrder = w.clinical.addOrder(an.actor(), e.id(), w.sieuAm);
        Encounter saved = w.clinical.saveNotes(an.actor(), e.id(), withOrder.version(), notes("Đau bụng"));
        refused("OPEN_ORDERS", () -> w.clinical.complete(an.actor(), e.id(), saved.version()));
        String order = saved.orders().getFirst().id();
        w.clinical.setOrderStatus(an.actor(), e.id(), order, OrderStatus.RESULT_LATER);
        assertEquals(EncounterStatus.COMPLETED, w.clinical.complete(an.actor(), e.id(), saved.version()).status());
        refused("LOCKED", () -> w.clinical.setOrderStatus(an.actor(), e.id(), order, OrderStatus.NOT_DONE));
        assertEquals(OrderStatus.DONE, w.clinical.setOrderStatus(an.actor(), e.id(), order, OrderStatus.DONE).orders().getFirst().status());
    }

    @Test
    @DisplayName("KB-02: hai tab cùng sửa, tab sau nhận STALE kèm phiên bản mới")
    void optimisticLock() {
        Encounter e = open(me, w.khamNoi);
        w.clinical.saveNotes(an.actor(), e.id(), e.version(), notes("A"));
        var x = refusal(() -> w.clinical.saveNotes(an.actor(), e.id(), e.version(), notes("B")));
        assertEquals("STALE", x.code());
        assertEquals(1, x.data().get("version"));
        assertEquals("A", w.clinical.encounter(an.actor(), e.id()).notes().diagnosis());
    }

    @Test
    @DisplayName("QT-16b: gói khám tự tạo chỉ định 0đ cho dịch vụ bên trong")
    void packageOrders() {
        var orders = open(me, w.goi).orders();
        assertEquals(1, orders.size());
        assertTrue(orders.getFirst().inPackage());
        assertEquals(0, orders.getFirst().price());
    }

    @Test
    @DisplayName("KB-03, QT-16: chỉ định phát sinh chốt giá, chỉ nhận dịch vụ cận lâm sàng, báo cho phiếu thu")
    void orders() {
        Encounter e = open(me, w.khamNoi);
        refused("NOT_AN_ADDON", () -> w.clinical.addOrder(an.actor(), e.id(), w.khamNoi));
        assertEquals(220_000, w.clinical.addOrder(an.actor(), e.id(), w.sieuAm).orders().getFirst().price());
        assertTrue(w.visitLog.contains("ordersChanged"));
    }

    @Test
    @DisplayName("KB-04, QT-15b: trùng dị ứng thì chặn; có lý do thì kê được và vào nhật ký; khai thêm dị ứng sau khi lưu nháp vẫn bị chặn lúc hoàn tất")
    void allergy() {
        w.patients.updateMedical(ha, me, new MedicalNotes(AllergyStatus.HAS, List.of(new Allergy("amoxicillin", "Nổi mẩn")), null));
        Encounter e = open(me, w.khamNoi);
        assertEquals("amoxicillin", e.patient().allergies().getFirst().label());
        var x = refusal(() -> w.clinical.savePrescription(an.actor(), e.id(), rx(drug("Hapacol", "Paracetamol", null), drug("Augmentin", "Amoxicillin + Acid clavulanic", null))));
        assertEquals("ALLERGY", x.code());
        assertEquals(List.of(Map.of("index", 1, "drug", "Augmentin", "allergy", "amoxicillin")), x.data().get("hits"));

        w.clinical.savePrescription(an.actor(), e.id(), rx(drug("Augmentin", "Amoxicillin + Acid clavulanic", "Đã dung nạp tốt năm 2025"), drug("Hapacol", "Paracetamol", null)));
        w.clinical.updateMedical(an.actor(), e.id(), new MedicalNotes(AllergyStatus.HAS, List.of(new Allergy("amoxicillin", null), new Allergy("paracetamol", null)), null));
        Encounter saved = w.clinical.saveNotes(an.actor(), e.id(), e.version(), notes("Viêm họng"));
        refused("ALLERGY", () -> w.clinical.complete(an.actor(), e.id(), saved.version()));
        w.clinical.savePrescription(an.actor(), e.id(), rx(drug("Augmentin", "Amoxicillin + Acid clavulanic", "Đã dung nạp tốt năm 2025")));
        w.clinical.complete(an.actor(), e.id(), saved.version());
        assertEquals(1, w.count("SELECT COUNT(*) FROM audit_logs WHERE action = 'ALLERGY_OVERRIDDEN' AND detail LIKE '%dung nạp%'"));
    }

    @Test
    @DisplayName("KB-05: trẻ dưới 72 tháng có đơn thì phải có cân nặng và người đưa khám")
    void childPrescription() {
        String child = w.walkInProfile("Trần Gia Bảo", 4);
        Encounter e = open(child, w.khamNoi);
        assertTrue(e.patient().needsWeight());
        Encounter saved = w.clinical.saveNotes(an.actor(), e.id(), e.version(), notes("Sốt siêu vi"));
        w.clinical.savePrescription(an.actor(), e.id(), rx(drug("Hapacol", "Paracetamol", null)));
        refused("INVALID", () -> w.clinical.complete(an.actor(), e.id(), saved.version()));
        w.clinical.savePrescription(an.actor(), e.id(), new PrescriptionForm(List.of(drug("Hapacol", "Paracetamol", null)), false, null, 16.5, "Nguyễn Thu Hà"));
        Encounter done = w.clinical.complete(an.actor(), e.id(), saved.version());
        w.clinical.prescriptionPdf(w.desk, w.clinical.prescriptionOf(w.desk, done.appointment().id()));
        assertEquals(16.5, w.printed.weightKg());
        assertEquals("48 tháng", w.printed.age());
    }

    @Test
    @DisplayName("QT-14, QT-15: phiếu đã khóa chỉ thêm bổ sung có lý do; đơn sai thì thay bằng đơn mới và báo bệnh nhân")
    void addendaAndReplacement() {
        Encounter e = open(me, w.khamNoi);
        refused("STILL_DRAFT", () -> w.clinical.addAddendum(an.actor(), e.id(), "x", "y"));
        w.clinical.savePrescription(an.actor(), e.id(), rx(drug("Hapacol", "Paracetamol", null)));
        Encounter done = finish(e, notes("Viêm họng"));
        refused("INVALID", () -> w.clinical.addAddendum(an.actor(), e.id(), "Kết quả máu bình thường", " "));
        assertEquals(1, w.clinical.addAddendum(an.actor(), e.id(), "Kết quả máu bình thường", "Kết quả về sau").addenda().size());
        String old = done.prescriptions().getFirst().id();
        Encounter replaced = w.clinical.replacePrescription(an.actor(), old, rx(drug("Efferalgan", "Paracetamol", null)), "Sai hàm lượng");
        assertEquals(PrescriptionStatus.ISSUED, replaced.prescriptions().getFirst().status());
        assertEquals(old, replaced.prescriptions().getFirst().replacesId());
        assertEquals(PrescriptionStatus.REPLACED, replaced.prescriptions().getLast().status());
        refused("NOT_CURRENT", () -> w.clinical.replacePrescription(an.actor(), old, rx(drug("X", "Y", null)), "Lần nữa"));
        w.mails.dispatch();
        assertTrue(w.mailbox.sent.getLast().subject().contains("đã được thay"));
        assertEquals(replaced.prescriptions().getFirst().id(), w.clinical.timeline(ha, me).getFirst().prescriptionId());
    }

    @Test
    @DisplayName("QT-15c: chỉ nhận PDF, JPG, PNG theo nội dung, tối đa 10 tệp; sau khi khóa phải ghi lý do")
    void files() {
        Encounter e = open(me, w.khamNoi);
        refused("FILE_TYPE", () -> w.clinical.attach(an.actor(), e.id(), null, "ket-qua.pdf", "<script>".getBytes(), null));
        refused("FILE_TOO_LARGE", () -> w.clinical.attach(an.actor(), e.id(), null, "to.pdf", new byte[10 * 1024 * 1024 + 1], null));
        var f = w.clinical.attach(an.actor(), e.id(), null, "C:\\Tài liệu\\siêu âm.exe", PDF, null).files().getFirst();
        assertEquals("siêu âm.pdf", f.name());
        finish(e, notes("Khỏe"));
        refused("INVALID", () -> w.clinical.attach(an.actor(), e.id(), null, "b.pdf", PDF, null));
        assertEquals(1, w.clinical.attach(an.actor(), e.id(), null, "b.pdf", PDF, "Kết quả gửi sau").addenda().size());
        assertEquals(1, w.count("SELECT COUNT(*) FROM email_outbox WHERE type = 'LATE_FILE'"));
        for (int i = 0; i < 8; i++) w.clinical.attach(an.actor(), e.id(), null, "c.pdf", PDF, "Kết quả gửi sau");
        refused("FILE_LIMIT", () -> w.clinical.attach(an.actor(), e.id(), null, "d.pdf", PDF, "Thêm"));
    }

    @Test
    @DisplayName("Tệp y tế chỉ tải được qua liên kết ký 5 phút của đúng người")
    void signedLinks() {
        Encounter e = open(me, w.khamNoi);
        String file = w.clinical.attach(an.actor(), e.id(), null, "a.pdf", PDF, null).files().getFirst().id();
        refused("NOT_FOUND", () -> w.clinical.fileLink(ha, file));
        finish(e, notes("Khỏe"));
        Actor minh = w.patient("Lê Minh", "0905550119");
        refused("NOT_FOUND", () -> w.clinical.fileLink(minh, file));
        refused("FORBIDDEN", () -> w.clinical.fileLink(w.desk, file));
        var link = w.clinical.fileLink(ha, file);
        long expires = Long.parseLong(link.url().replaceAll(".*expires=(\\d+).*", "$1"));
        String signature = link.url().replaceAll(".*signature=", "");
        assertArrayEquals(PDF, w.clinical.download(file, expires, signature).content());
        refused("LINK_EXPIRED", () -> w.clinical.download(file, expires + 600, signature));
        w.clock.plus(Duration.ofSeconds(301));
        refused("LINK_EXPIRED", () -> w.clinical.download(file, expires, signature));
    }

    @Test
    @DisplayName("SRS 8.2 mục 7: bệnh nhân khác nhận 404, lễ tân nhận 403, bác sĩ không liên quan nhận 404")
    void privacy() {
        Encounter e = open(me, w.khamNoi);
        w.clinical.savePrescription(an.actor(), e.id(), rx(drug("Hapacol", "Paracetamol", null)));
        String rxId = finish(e, notes("Viêm họng")).prescriptions().getFirst().id();
        Actor minh = w.patient("Lê Minh", "0905550119");
        refused("NOT_FOUND", () -> w.clinical.prescriptionPdf(minh, rxId));
        refused("NOT_FOUND", () -> w.clinical.result(minh, e.id()));
        refused("NOT_FOUND", () -> w.clinical.timeline(minh, me));
        refused("FORBIDDEN", () -> w.clinical.encounter(w.desk, e.id()));
        refused("NOT_FOUND", () -> w.clinical.encounter(binh.actor(), e.id()));
        refused("NOT_FOUND", () -> w.clinical.addAddendum(binh.actor(), e.id(), "a", "b"));
        w.clock.plus(Duration.ofDays(400));
        assertNotNull(w.clinical.encounter(an.actor(), e.id()), "bác sĩ đã khám vẫn xem lại được");
    }

    @Test
    @DisplayName("Chủ phòng khám chỉ xem bệnh án khi mở khẩn cấp có lý do, trong 30 phút, luôn vào nhật ký")
    void breakGlass() {
        Encounter e = open(me, w.khamNoi);
        finish(e, notes("Viêm họng"));
        refused("NEEDS_BREAK_GLASS", () -> w.clinical.historyFor(w.admin, me));
        refused("INVALID", () -> w.clinical.breakGlass(w.admin, me, "xem"));
        w.clinical.breakGlass(w.admin, me, "Người bệnh khiếu nại đơn thuốc ngày 04/01");
        assertEquals(1, w.clinical.historyFor(w.admin, me).size());
        assertFalse(w.clinical.encounter(w.admin, e.id()).editable());
        w.clock.plus(Duration.ofMinutes(30));
        refused("NEEDS_BREAK_GLASS", () -> w.clinical.encounter(w.admin, e.id()));
        assertEquals(1, w.count("SELECT COUNT(*) FROM audit_logs WHERE action = 'BREAK_GLASS'"));
    }

    @Test
    @DisplayName("KB-07, QT-20: đề nghị tái khám nhắc trước 3 ngày một lần, đặt rồi hủy thì mở lại, quá 14 ngày thì hết hạn")
    void followUp() {
        Encounter e = open(me, w.khamNoi);
        var day = MONDAY.plusDays(10);
        refused("INVALID", () -> w.clinical.saveNotes(an.actor(), e.id(), e.version(), new Notes(null, null, null, "A", null, null, MONDAY, null)));
        finish(e, new Notes(null, null, null, "Viêm họng", null, null, day, "Soi lại họng"));
        var f = w.clinical.followUps(ha).getFirst();
        assertEquals("Đỗ Văn An", f.doctorName());
        assertEquals(0, w.clinical.sweepFollowUps());
        w.clock.at(MONDAY.plusDays(7), "08:00");
        assertEquals(1, w.clinical.sweepFollowUps());
        assertEquals(0, w.clinical.sweepFollowUps());
        w.shift(an, w.p1, day, "08:00", "10:00");
        String booked = w.booking.book(ha, new Book(me, w.khamNoi, an.id(), World.at(day, "08:00"), null, 200_000L, f.id()), Ids.next()).appointment().id();
        assertTrue(w.clinical.followUps(ha).isEmpty());
        refused("FOLLOW_UP_USED", () -> w.booking.book(ha, new Book(me, w.khamNoi, an.id(), World.at(day, "09:00"), null, 200_000L, f.id()), Ids.next()));
        w.booking.cancelMine(ha, booked, "Bận");
        assertEquals(1, w.clinical.followUps(ha).size());
        w.clock.at(day.plusDays(14), "08:00");
        assertEquals(0, w.clinical.sweepFollowUps());
        w.clock.at(day.plusDays(15), "08:00");
        assertEquals(1, w.clinical.sweepFollowUps());
        assertTrue(w.clinical.followUps(ha).isEmpty());
    }

    @Test
    @DisplayName("QT-28: phiếu khám dở từ hôm trước vẫn hiện cho bác sĩ, hoàn tất được và quầy thu được tiền")
    void unfinishedFromYesterday() {
        Encounter e = open(me, w.khamNoi);
        assertTrue(w.clinical.unfinished(an.actor()).isEmpty(), "trong ngày thì đã có ở hàng đợi");
        w.clock.at(MONDAY.plusDays(1), "08:00");
        w.reception.closeAbandoned();
        assertTrue(w.reception.myQueue(an.actor()).isEmpty());
        assertEquals(List.of(e.appointment().id()), w.clinical.unfinished(an.actor()).stream().map(a -> a.id()).toList());
        assertTrue(w.clinical.unfinished(binh.actor()).isEmpty());
        refused("HAS_OPEN_EXAM", () -> w.catalog.setStaffActive(w.admin, an.actor().userId(), false));
        finish(e, notes("Viêm họng cấp"));
        assertTrue(w.clinical.unfinished(an.actor()).isEmpty());
        assertEquals(200_000, w.billing.invoiceOfAppointment(w.desk, e.appointment().id()).remaining());
    }

    @Test
    @DisplayName("QT-29: một đơn không có hai dòng cùng một thuốc")
    void noDuplicateMedicine() {
        Encounter e = open(me, w.khamNoi);
        String id = w.catalog.saveMedicine(w.admin, null, new vn.songtu.clinic.application.catalog.in.CatalogViews.Medicine(null, "Hapacol 500", "Paracetamol", "500 mg", "viên", "Uống", false)).id();
        DrugLine line = new DrugLine(id, "Hapacol 500", "Paracetamol", "500 mg", "viên", "Uống", 1, 0, 0, 1, 5, null, null, null);
        var x = refusal(() -> w.clinical.savePrescription(an.actor(), e.id(), rx(line, line)));
        assertEquals("Hapacol 500 đã có trong đơn. Gộp liều vào một dòng.", x.fields().get("items[1].name"));
        assertEquals(1, w.clinical.savePrescription(an.actor(), e.id(), rx(line)).prescriptions().getFirst().items().size());
        refused("INVALID", () -> w.clinical.replacePrescription(an.actor(), "x", null, "Sai liều"));
    }
}
