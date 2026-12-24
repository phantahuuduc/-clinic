package vn.songtu.clinic.web;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import vn.songtu.clinic.application.shared.Page;

/**
 * Giao diện dùng kiểu dữ liệu sinh từ chính controller, nên máy chủ đổi API mà quên giao diện thì CI báo ngay.
 * Sinh lại: {@code CONTRACT=write mvn -pl adapter-web -am test}.
 */
class ContractTest {

    private static final String PREFIX = "/api/v1";

    /** Trường trong câu trả lời có thể null; kiểu bọc (Long, Integer, Double) luôn được coi là có thể null. */
    private static final Set<String> NULLABLE = Set.of(
        "AdminReview.comment", "AdminReview.hiddenReason",
        "Allergy.reaction",
        "AppointmentView.reason", "AppointmentView.confirmDeadline", "AppointmentView.cancelBy", "AppointmentView.cancelReason", "AppointmentView.checkedInAt", "AppointmentView.patientPhone",
        "AuditEntry.actorName", "AuditEntry.actorRole", "AuditEntry.entityId", "AuditEntry.detail", "AuditEntry.ip",
        "BoardRoom.current",
        "CallTask.result", "CallTask.note",
        "CashShift.closedAt", "CashShift.diffReason", "CashShift.handoverNote",
        "CurrentShift.shift",
        "DeskLookup.problemCode", "DeskLookup.problem", "DeskLookup.position",
        "DeskProfile.phone", "DeskProfile.identityLast4", "DeskProfile.address", "DeskProfile.guardianName",
        "DoctorCard.bio", "DoctorCard.title",
        "DrugLine.ingredient", "DrugLine.strength", "DrugLine.route", "DrugLine.instruction", "DrugLine.allergyReason",
        "Encounter.companionName", "Encounter.completedAt",
        "FileInfo.orderId",
        "FollowUp.note",
        "HistoryItem.diagnosis", "HistoryItem.prescriptionId",
        "InvoiceDetail.vietQr",
        "InvoiceSummary.issuedAt", "InvoiceSummary.patientPhone",
        "Item.note", "Item.link",
        "Me.email", "Me.phone",
        "Medicine.ingredient", "Medicine.strength", "Medicine.route",
        "ModelStatus.problem",
        "MyReview.comment",
        "Notes.vitals", "Notes.symptoms", "Notes.examination", "Notes.diagnosis", "Notes.icd10", "Notes.advice", "Notes.followUpDate", "Notes.followUpNote",
        "PatientMedical.chronicNotes",
        "Payment.bankRef", "Payment.reason",
        "PlannedDay.problem",
        "Prescription.code", "Prescription.replacesId", "Prescription.replaceReason", "Prescription.note", "Prescription.issuedAt",
        "Profile.phone", "Profile.identityLast4", "Profile.address", "Profile.guardianName", "Profile.chronicNotes",
        "PublicReview.comment",
        "QueueEntry.priorityReason", "QueueEntry.calledAt", "QueueEntry.companionName", "QueueEntry.checkedInAt",
        "Request.decidedByName", "Request.decidedAt", "Request.decisionNote",
        "Revenue.from", "Revenue.name",
        "Service.specialtyId", "Service.specialtyName", "Service.description",
        "ShiftView.cutFrom", "ShiftView.cancelReason",
        "Specialty.description",
        "Staff.phone", "Staff.doctor",
        "StaffDoctor.doctorId", "StaffDoctor.title", "StaffDoctor.bio",
        "Ticket.queue", "Ticket.qr",
        "Visits.from", "Visits.name");

    private final Map<String, Class<?>> named = new TreeMap<>();
    private final Map<Class<?>, String> names = new java.util.HashMap<>();
    private final Set<Class<?>> requests = new java.util.HashSet<>();
    private final Set<Class<?>> responses = new java.util.HashSet<>();

    @Test
    @DisplayName("SDS 4: kiểu dữ liệu của giao diện khớp với API")
    void webClientMatchesControllers() throws Exception {
        String expected = generate();
        Path file = webRoot().resolve("src/api/schema.ts");
        if ("write".equals(System.getenv("CONTRACT"))) {
            Files.createDirectories(file.getParent());
            Files.writeString(file, expected);
        }
        assertEquals(expected, Files.readString(file), "API đã đổi. Sinh lại web/src/api/schema.ts theo hướng dẫn ở đầu lớp này.");
    }

    private static Path webRoot() {
        Path p = Path.of("").toAbsolutePath();
        while (p != null && !Files.isDirectory(p.resolve("web/src"))) p = p.getParent();
        assertNotNull(p, "không tìm thấy thư mục web");
        return p.resolve("web");
    }

    private String generate() throws Exception {
        StringBuilder calls = new StringBuilder();
        File dir = new File(new File(ErrorHandler.class.getProtectionDomain().getCodeSource().getLocation().toURI()), "vn/songtu/clinic/web");
        for (File f : Arrays.stream(dir.listFiles((d, n) -> n.endsWith("Controller.class"))).sorted().toList()) {
            Class<?> c = Class.forName("vn.songtu.clinic.web." + f.getName().replace(".class", ""));
            calls.append("\nexport const ").append(lower(c.getSimpleName().replace("Controller", ""))).append(" = {\n");
            List<Endpoint> endpoints = new ArrayList<>();
            for (Method m : c.getDeclaredMethods()) endpoints.addAll(endpoints(c, m));
            endpoints.sort(Comparator.comparing(Endpoint::name));
            assertEquals(endpoints.size(), endpoints.stream().map(Endpoint::name).distinct().count(), "trùng tên phương thức trong " + c);
            for (Endpoint e : endpoints) calls.append("  ").append(e.name()).append(": ").append(function(e)).append(",\n");
            calls.append("};\n");
        }
        StringBuilder types = new StringBuilder();
        for (int before = -1; before != requests.size() + responses.size(); ) {
            before = requests.size() + responses.size();
            List.copyOf(named.values()).forEach(this::declare);
        }
        named.forEach((name, t) -> types.append(declare(t)));
        return "// Sinh tự động từ controller bằng ContractTest. Đừng sửa tay.\nimport { send } from './http';\n" + types + calls;
    }

    private record Endpoint(String name, String verb, String path, Method method) { }

    private static List<Endpoint> endpoints(Class<?> c, Method m) {
        String verb;
        String[] paths;
        if (m.isAnnotationPresent(GetMapping.class)) { verb = "GET"; paths = m.getAnnotation(GetMapping.class).value(); }
        else if (m.isAnnotationPresent(PostMapping.class)) { verb = "POST"; paths = m.getAnnotation(PostMapping.class).value(); }
        else if (m.isAnnotationPresent(PutMapping.class)) { verb = "PUT"; paths = m.getAnnotation(PutMapping.class).value(); }
        else if (m.isAnnotationPresent(DeleteMapping.class)) { verb = "DELETE"; paths = m.getAnnotation(DeleteMapping.class).value(); }
        else return List.of();
        String base = c.getAnnotation(RequestMapping.class).value()[0].substring(PREFIX.length());
        if (paths.length == 0) paths = new String[] {""};
        List<Endpoint> out = new ArrayList<>();
        for (int i = 0; i < paths.length; i++) {
            String full = base + paths[i];
            // Một phương thức mở ở nhiều khu: khu sau thêm tên khu phía trước, ví dụ doctorVisits.
            String name = i == 0 ? m.getName() : full.split("/")[1] + Character.toUpperCase(m.getName().charAt(0)) + m.getName().substring(1);
            out.add(new Endpoint(name, verb, full, m));
        }
        return out;
    }

    private String function(Endpoint e) {
        List<String> args = new ArrayList<>();
        List<String> query = new ArrayList<>();
        List<String> options = new ArrayList<>();
        boolean needed = false;
        for (Parameter p : e.method().getParameters()) {
            if (p.isAnnotationPresent(PathVariable.class)) args.add(p.getAnnotation(PathVariable.class).value() + ": string");
            else if (p.isAnnotationPresent(RequestBody.class)) { args.add("body: " + type(p.getParameterizedType(), true)); options.add("body"); }
            else if (p.isAnnotationPresent(RequestHeader.class)) { args.add("key: string"); options.add("key"); }
            else if (p.getType() == MultipartFile.class) { args.add("file: File"); options.add("file"); }
            else if (p.isAnnotationPresent(RequestParam.class)) {
                RequestParam r = p.getAnnotation(RequestParam.class);
                boolean optional = !r.required() || r.defaultValue().matches("\\w+");
                needed |= !optional;
                query.add(r.value() + (optional ? "?: " : ": ") + type(p.getParameterizedType(), true) + (optional ? " | null" : ""));
            } else assertTrue(p.isAnnotationPresent(CookieValue.class) || p.getType().getSimpleName().matches("Actor|ClientIp"), "tham số lạ: " + e.method() + " " + p);
        }
        if (!query.isEmpty()) { args.add("query: { " + String.join("; ", query) + " }" + (needed ? "" : " = {}")); options.add("query"); }
        Type out = e.method().getGenericReturnType();
        if (out instanceof ParameterizedType t && t.getRawType() == ResponseEntity.class) out = t.getActualTypeArguments()[0];
        String path = e.path().replaceAll("\\{([^}]+)}", "\\${$1}");
        return "(" + String.join(", ", args) + ") => send<" + type(out, false) + ">('" + e.verb() + "', `" + path + "`" + (options.isEmpty() ? "" : ", { " + String.join(", ", options) + " }") + ")";
    }

    private String type(Type t, boolean request) {
        if (t instanceof ParameterizedType p) {
            Class<?> raw = (Class<?>) p.getRawType();
            if (Collection.class.isAssignableFrom(raw)) return array(type(p.getActualTypeArguments()[0], request));
            if (Map.class.isAssignableFrom(raw)) return "Record<string, " + type(p.getActualTypeArguments()[1], request) + ">";
            if (raw == Page.class) { register(raw, request); return "Page<" + type(p.getActualTypeArguments()[0], request) + ">"; }
            throw new AssertionError("Chưa hỗ trợ kiểu " + t);
        }
        if (!(t instanceof Class<?> c)) return "T";
        if (c == String.class || c == Instant.class || c == LocalDate.class || c == LocalTime.class) return "string";
        if (c == boolean.class || c == Boolean.class) return "boolean";
        if (c.isPrimitive() && c != void.class || Number.class.isAssignableFrom(c)) return "number";
        if (c == void.class || c == Void.class) return "void";
        if (c == byte[].class) return "Blob";
        if (c == Object.class) return "unknown";
        assertTrue(c.isRecord() || c.isEnum(), "Chưa hỗ trợ kiểu " + c);
        register(c, request);
        return name(c);
    }

    private static String array(String of) { return of.contains("|") ? "(" + of + ")[]" : of + "[]"; }

    private void register(Class<?> c, boolean request) {
        (request ? requests : responses).add(c);
        if (names.containsKey(c)) return;
        // Trùng tên thì kiểu gặp sau mang thêm tên lớp bao ngoài, ví dụ ClinicalReasonBody.
        String plain = c.getSimpleName();
        String name = named.containsKey(plain) ? c.getEnclosingClass().getSimpleName().replaceAll("(Controller|UseCases|Views)$", "") + plain : plain;
        assertNull(named.put(name, c), "Trùng tên kiểu " + name);
        names.put(c, name);
    }

    private String name(Class<?> c) { return names.get(c); }

    private String declare(Class<?> c) {
        if (c.isEnum()) return "\nexport type " + name(c) + " = " + Arrays.stream(c.getEnumConstants()).map(x -> "'" + ((Enum<?>) x).name() + "'").collect(Collectors.joining(" | ")) + ";\n";
        boolean request = requests.contains(c);
        boolean onlyRequest = request && !responses.contains(c);
        StringBuilder s = new StringBuilder("\nexport interface " + name(c) + (c == Page.class ? "<T>" : "") + " {\n");
        for (RecordComponent r : c.getRecordComponents()) {
            String field = type(r.getGenericType(), request);
            if (!onlyRequest) type(r.getGenericType(), false);
            boolean boxed = !r.getType().isPrimitive() && (Number.class.isAssignableFrom(r.getType()) || r.getType() == Boolean.class);
            boolean nullable = boxed || NULLABLE.contains(name(c) + "." + r.getName());
            // Kiểu chỉ dùng để gửi: trường không phải kiểu nguyên thủy được bỏ trống, máy chủ tự kiểm tra và trả lỗi theo trường.
            boolean optional = onlyRequest && !r.getType().isPrimitive();
            s.append("  ").append(r.getName()).append(optional ? "?: " : ": ").append(field).append(nullable || optional ? " | null" : "").append(";\n");
        }
        return s.append("}\n").toString();
    }

    private static String lower(String s) { return Character.toLowerCase(s.charAt(0)) + s.substring(1); }

    @Test
    void nullableListHasNoStaleNames() throws Exception {
        generate();
        Set<String> real = new TreeSet<>();
        named.forEach((n, c) -> { if (c.isRecord()) for (RecordComponent r : c.getRecordComponents()) real.add(n + "." + r.getName()); });
        assertEquals(Set.of(), NULLABLE.stream().filter(n -> !real.contains(n)).collect(Collectors.toSet()));
    }
}
