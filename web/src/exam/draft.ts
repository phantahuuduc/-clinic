import type { DrugLine, Encounter, Medicine, Notes, PrescriptionForm, Vitals } from '@/api/schema';

/** Bản đang gõ: mọi ô là chữ, đổi sang số lúc lưu. */
export interface Draft {
  temperature: string; pulse: string; pressure: string; spo2: string; respiration: string; heightCm: string; weightKg: string;
  symptoms: string; examination: string; diagnosis: string; icd10: string; advice: string; followUpDate: string; followUpNote: string;
  items: DrugLine[]; longTerm: boolean; rxNote: string; companionName: string;
}

const text = (v: number | string | null | undefined) => (v === null || v === undefined ? '' : String(v).replace('.', ','));

export function toDraft(e: Encounter): Draft {
  const v = e.notes.vitals;
  const rx = e.prescriptions.find((p) => p.status === 'DRAFT') ?? e.prescriptions.find((p) => p.status === 'ISSUED');
  return {
    temperature: text(v?.temperature), pulse: text(v?.pulse), pressure: v?.systolic ? `${v.systolic}/${v.diastolic}` : '', spo2: text(v?.spo2), respiration: text(v?.respiration),
    heightCm: text(v?.heightCm), weightKg: text(e.weightKg),
    symptoms: e.notes.symptoms ?? e.appointment.reason ?? '', examination: e.notes.examination ?? '', diagnosis: e.notes.diagnosis ?? '', icd10: e.notes.icd10 ?? '', advice: e.notes.advice ?? '',
    followUpDate: e.notes.followUpDate ?? '', followUpNote: e.notes.followUpNote ?? '',
    items: rx?.items ?? [], longTerm: rx?.longTerm ?? false, rxNote: rx?.note ?? '', companionName: e.companionName ?? '',
  };
}

const number = (raw: string) => {
  const n = Number(raw.replace(',', '.'));
  return raw.trim() === '' || Number.isNaN(n) ? null : n;
};

const whole = (raw: string) => {
  const n = number(raw);
  return n === null ? null : Math.round(n);
};

export function toNotes(d: Draft): Notes {
  const [systolic, diastolic] = d.pressure.split(/[/\s]+/);
  const vitals: Vitals = {
    temperature: number(d.temperature), pulse: whole(d.pulse), systolic: whole(systolic ?? ''), diastolic: whole(diastolic ?? ''), spo2: whole(d.spo2), respiration: whole(d.respiration), heightCm: number(d.heightCm),
  };
  return {
    vitals, symptoms: d.symptoms || null, examination: d.examination || null, diagnosis: d.diagnosis || null, icd10: d.icd10 || null, advice: d.advice || null,
    followUpDate: d.followUpDate || null, followUpNote: d.followUpDate ? d.followUpNote || null : null,
  };
}

export const toPrescription = (d: Draft): PrescriptionForm => ({ items: d.items, longTerm: d.longTerm, note: d.rxNote || null, weightKg: number(d.weightKg), companionName: d.companionName || null });

export const newLine = (m: Medicine): DrugLine => ({
  medicineId: m.id, name: m.name, ingredient: m.ingredient, strength: m.strength, unit: m.unit, route: m.route, morning: 0, noon: 0, afternoon: 0, evening: 0, days: 5, quantity: null, instruction: null, allergyReason: null,
});

/** Tổng số lượng nếu bác sĩ không tự nhập: tổng liều một ngày nhân số ngày, làm tròn lên. */
export const suggested = (d: DrugLine) => Math.ceil((d.morning + d.noon + d.afternoon + d.evening) * d.days - 1e-9);

/** Dòng chưa điền xong thì khoan lưu, để bác sĩ không bị báo lỗi khi đang gõ dở. */
export const isFilled = (d: DrugLine) => d.days >= 1 && (suggested(d) > 0 || ((d.instruction ?? '').trim() !== '' && (d.quantity ?? 0) > 0));

export const NOTE_KEYS = ['temperature', 'pulse', 'pressure', 'spo2', 'respiration', 'heightCm', 'symptoms', 'examination', 'diagnosis', 'icd10', 'advice', 'followUpDate', 'followUpNote'] as const;
