// Sinh tự động từ controller bằng ContractTest. Đừng sửa tay.
import { send } from './http';

export interface ActiveBody {
  active: boolean;
}

export interface AddProfile {
  form?: PatientForm | null;
  relation?: Relation | null;
  consent: boolean;
  childAsked: boolean;
  acceptDuplicate: boolean;
}

export interface Addendum {
  content: string;
  reason: string;
  doctorName: string;
  at: string;
}

export interface AddendumBody {
  content?: string | null;
  reason?: string | null;
}

export interface AdminReview {
  id: string;
  appointmentCode: string;
  patientName: string;
  doctorName: string;
  stars: number;
  comment: string | null;
  createdAt: string;
  hiddenReason: string | null;
}

export interface Allergy {
  label: string;
  reaction: string | null;
}

export type AllergyStatus = 'UNKNOWN' | 'NONE' | 'HAS';

export type AppointmentStatus = 'PENDING' | 'CONFIRMED' | 'CHECKED_IN' | 'IN_PROGRESS' | 'COMPLETED' | 'CANCELLED' | 'NO_SHOW';

export interface AppointmentView {
  id: string;
  code: string;
  patientId: string;
  patientCode: string;
  patientName: string;
  patientDob: string;
  patientPhone: string | null;
  doctorId: string;
  doctorName: string;
  serviceId: string;
  serviceName: string;
  durationMin: number;
  shiftId: string;
  roomCode: string;
  roomName: string;
  startAt: string;
  endAt: string;
  status: AppointmentStatus;
  source: Source;
  price: number;
  reason: string | null;
  confirmDeadline: string | null;
  rescheduleCount: number;
  overbook: boolean;
  cancelBy: CancelBy | null;
  cancelReason: string | null;
  checkedInAt: string | null;
  delayMin: number;
  shiftStatus: string;
}

export type AssistantSource = 'AI' | 'RULES' | 'SAFETY';

export interface AuditEntry {
  id: string;
  at: string;
  actorName: string | null;
  actorRole: Role | null;
  action: string;
  entity: string;
  entityId: string | null;
  detail: string | null;
  ip: string | null;
}

export interface Availability {
  doctorId: string;
  doctorName: string;
  date: string;
  price: number;
  starts: string[];
}

export interface BoardRoom {
  roomCode: string;
  roomName: string;
  current: string | null;
  next: string[];
}

export interface Book {
  patientId?: string | null;
  serviceId?: string | null;
  doctorId?: string | null;
  startAt?: string | null;
  reason?: string | null;
  expectedPrice?: number | null;
  followUpId?: string | null;
}

export interface CallBody {
  result?: CallResult | null;
  note?: string | null;
}

export type CallResult = 'COMING' | 'CANCELLED' | 'NO_ANSWER';

export interface CallTask {
  id: string;
  reason: string;
  result: string | null;
  note: string | null;
  createdAt: string;
  appointment: AppointmentView;
}

export interface CancelBody {
  from?: string | null;
  reason?: string | null;
}

export type CancelBy = 'PATIENT' | 'CLINIC' | 'SYSTEM';

export interface CancelResult {
  shiftId: string;
  status: ShiftStatus;
  pending: number;
}

export interface Card {
  kind: CardKind;
  title: string;
  items: Item[];
}

export type CardKind = 'EMERGENCY' | 'OPENINGS' | 'DOCTORS' | 'SERVICES' | 'APPOINTMENTS' | 'LOGIN' | 'STATS';

export interface CashShift {
  id: string;
  cashierName: string;
  openedAt: string;
  openingCash: number;
  closedAt: string | null;
  cashIn: number;
  cashOut: number;
  transferIn: number;
  transferOut: number;
  expectedCash: number;
  countedCash: number | null;
  diffReason: string | null;
  handoverNote: string | null;
  unpaidInvoices: number;
}

export interface ChatBody {
  messages?: Message[] | null;
}

export interface CheckIn {
  identityNo?: string | null;
  address?: string | null;
  weightKg?: number | null;
  companionName?: string | null;
  priority?: PriorityReason | null;
}

export interface Chip {
  label: string;
  link: string;
}

export interface ClinicInfo {
  name: string;
  address: string;
  hotline: string;
  email: string;
  openingHours: Record<string, Hours>;
  cancelHours: number;
  minLeadHours: number;
  maxAheadDays: number;
  policyVersion: string;
  now: string;
}

export interface ClinicSettings {
  info: Info;
  openingHours: Record<string, Hours>;
  rules: Rules;
}

export interface ClinicalReasonBody {
  reason?: string | null;
}

export interface CloseShift {
  countedCash: number;
  diffReason?: string | null;
  handoverNote?: string | null;
}

export interface CodeBody {
  code?: string | null;
}

export interface CompleteBody {
  version: number;
}

export interface ConsentBody {
  granted: boolean;
}

export type ConsentStatus = 'GRANTED' | 'WITHDRAWN';

export interface CreateShifts {
  plan?: ShiftPlan | null;
  publish: boolean;
  acceptSkipped: boolean;
}

export interface CurrentShift {
  shift: CashShift | null;
}

export type DayOfWeek = 'MONDAY' | 'TUESDAY' | 'WEDNESDAY' | 'THURSDAY' | 'FRIDAY' | 'SATURDAY' | 'SUNDAY';

export interface DecideBody {
  approve: boolean;
  note?: string | null;
}

export interface DelayBody {
  minutes: number;
}

export interface DeskCancelBody {
  reason?: string | null;
  byPatient: boolean;
}

export interface DeskLookup {
  appointment: AppointmentView;
  problemCode: string | null;
  problem: string | null;
  missing: string[];
  debt: number;
  position: Position | null;
}

export interface DeskPatient {
  form?: PatientForm | null;
  consent: boolean;
  childAsked: boolean;
  acceptDuplicate: boolean;
}

export interface DeskProfile {
  id: string;
  code: string;
  fullName: string;
  dob: string;
  age: string;
  gender: Gender;
  phone: string | null;
  identityLast4: string | null;
  address: string | null;
  guardianName: string | null;
  allergyStatus: AllergyStatus;
  consentStatus: ConsentStatus;
  linked: boolean;
}

export interface DoctorCard {
  id: string;
  fullName: string;
  title: string | null;
  specialtyId: string;
  specialtyName: string;
  bio: string | null;
  yearsPractising: number;
  services: OfferedService[];
  rating: number | null;
  reviewCount: number;
}

export interface DrugLine {
  medicineId: string;
  name: string;
  ingredient: string | null;
  strength: string | null;
  unit: string;
  route: string | null;
  morning: number;
  noon: number;
  afternoon: number;
  evening: number;
  days: number;
  quantity: number | null;
  instruction: string | null;
  allergyReason: string | null;
}

export interface Encounter {
  id: string;
  status: EncounterStatus;
  version: number;
  appointment: AppointmentView;
  patient: PatientMedical;
  notes: Notes;
  weightKg: number | null;
  companionName: string | null;
  orders: Order[];
  files: FileInfo[];
  prescriptions: Prescription[];
  addenda: Addendum[];
  completedAt: string | null;
  editable: boolean;
}

export type EncounterStatus = 'DRAFT' | 'COMPLETED';

export interface FileInfo {
  id: string;
  orderId: string | null;
  name: string;
  mime: string;
  size: number;
  createdAt: string;
}

export interface FollowUp {
  id: string;
  patientId: string;
  patientName: string;
  doctorId: string;
  doctorName: string;
  serviceId: string;
  serviceName: string;
  suggestedDate: string;
  note: string | null;
}

export interface ForgotBody {
  email?: string | null;
}

export type Gender = 'MALE' | 'FEMALE' | 'OTHER';

export interface GrantBody {
  expiresAt: string;
}

export type Grouping = 'DAY' | 'WEEK' | 'MONTH';

export interface HideBody {
  reason?: string | null;
}

export interface HistoryItem {
  encounterId: string;
  appointmentId: string;
  at: string;
  doctorName: string;
  serviceName: string;
  diagnosis: string | null;
  prescriptionId: string | null;
  fileCount: number;
}

export interface Holiday {
  day: string;
  name: string;
}

export interface Hours {
  open: string;
  close: string;
}

export interface IdBody {
  id: string;
}

export interface Info {
  name: string;
  address: string;
  hotline: string;
  email: string;
  bankBin: string;
  bankAccount: string;
  bankHolder: string;
  policyVersion: string;
}

export interface InvoiceDetail {
  invoice: InvoiceSummary;
  lines: Line[];
  payments: Payment[];
  requests: Request[];
  remaining: number;
  vietQr: string | null;
  bankAccount: string;
  bankHolder: string;
  otherDebt: number;
}

export type InvoiceStatus = 'DRAFT' | 'ISSUED' | 'PARTIAL' | 'PAID' | 'VOID';

export interface InvoiceSummary {
  id: string;
  code: string;
  status: InvoiceStatus;
  appointmentId: string;
  appointmentCode: string;
  patientId: string;
  patientName: string;
  patientPhone: string | null;
  doctorName: string;
  serviceName: string;
  subtotal: number;
  discount: number;
  total: number;
  paid: number;
  refunded: number;
  createdAt: string;
  issuedAt: string | null;
}

export interface Item {
  title: string;
  note: string | null;
  link: string | null;
  chips: Chip[];
}

export interface LeaveBody {
  reason?: string | null;
}

export interface Line {
  name: string;
  amount: number;
}

export interface LinkCode {
  code: string;
  expiresAt: string;
}

export interface LoginBody {
  login?: string | null;
  password?: string | null;
}

export interface Me {
  id: string;
  fullName: string;
  email: string | null;
  phone: string | null;
  role: Role;
}

export interface MedicalNotes {
  allergyStatus?: AllergyStatus | null;
  allergies?: Allergy[] | null;
  chronicNotes?: string | null;
}

export interface Medicine {
  id: string;
  name: string;
  ingredient: string | null;
  strength: string | null;
  unit: string;
  route: string | null;
  hidden: boolean;
}

export interface Message {
  mine: boolean;
  text?: string | null;
}

export type Method = 'CASH' | 'TRANSFER';

export interface ModelStatus {
  model: string;
  working: boolean;
  problem: string | null;
}

export interface MyReview {
  stars: number | null;
  comment: string | null;
  open: boolean;
  closesAt: string;
}

export interface Notes {
  vitals: Vitals | null;
  symptoms: string | null;
  examination: string | null;
  diagnosis: string | null;
  icd10: string | null;
  advice: string | null;
  followUpDate: string | null;
  followUpNote: string | null;
}

export interface NotesBody {
  version: number;
  notes?: Notes | null;
}

export interface OfferedService {
  serviceId: string;
  name: string;
  price: number;
  durationMin: number;
}

export interface OpenBody {
  openingCash: number;
}

export interface Order {
  id: string;
  serviceId: string;
  name: string;
  price: number;
  inPackage: boolean;
  status: OrderStatus;
}

export interface OrderBody {
  serviceId?: string | null;
}

export type OrderStatus = 'ORDERED' | 'DONE' | 'RESULT_LATER' | 'NOT_DONE';

export interface OrderStatusBody {
  status?: OrderStatus | null;
}

export interface Page<T> {
  items: T[];
  page: number;
  size: number;
  total: number;
}

export interface PasswordBody {
  current?: string | null;
  password?: string | null;
}

export interface PatientForm {
  fullName?: string | null;
  dob?: string | null;
  gender?: Gender | null;
  phone?: string | null;
  identityNo?: string | null;
  address?: string | null;
  guardianName?: string | null;
}

export interface PatientMedical {
  id: string;
  code: string;
  fullName: string;
  dob: string;
  age: string;
  gender: Gender;
  allergyStatus: AllergyStatus;
  allergies: Allergy[];
  chronicNotes: string | null;
  needsWeight: boolean;
}

export interface PayBody {
  parts?: PaymentPart[] | null;
}

export interface Payment {
  id: string;
  kind: PaymentKind;
  method: Method;
  amount: number;
  bankRef: string | null;
  reason: string | null;
  at: string;
  cashierName: string;
}

export type PaymentKind = 'PAY' | 'REFUND';

export interface PaymentPart {
  method?: Method | null;
  amount: number;
  bankRef?: string | null;
}

export interface PlannedDay {
  date: string;
  slots: number;
  problem: string | null;
}

export interface Position {
  label: string;
  status: TicketStatus;
  ahead: number;
  delayMin: number;
}

export interface Prescription {
  id: string;
  code: string | null;
  status: PrescriptionStatus;
  replacesId: string | null;
  replaceReason: string | null;
  longTerm: boolean;
  note: string | null;
  issuedAt: string | null;
  items: DrugLine[];
}

export interface PrescriptionForm {
  items?: DrugLine[] | null;
  longTerm: boolean;
  note?: string | null;
  weightKg?: number | null;
  companionName?: string | null;
}

export type PrescriptionStatus = 'DRAFT' | 'ISSUED' | 'REPLACED';

export interface PriorityBody {
  reason?: PriorityReason | null;
}

export type PriorityReason = 'EMERGENCY' | 'UNDER_6' | 'PREGNANT' | 'SEVERE_DISABILITY' | 'OVER_75';

export interface Profile {
  id: string;
  code: string;
  relation: Relation;
  fullName: string;
  dob: string;
  age: string;
  gender: Gender;
  phone: string | null;
  identityLast4: string | null;
  address: string | null;
  guardianName: string | null;
  allergyStatus: AllergyStatus;
  allergies: Allergy[];
  chronicNotes: string | null;
  consentStatus: ConsentStatus;
}

export interface PublicReview {
  author: string;
  stars: number;
  comment: string | null;
  at: string;
}

export interface QueueEntry {
  id: string;
  appointmentId: string;
  label: string;
  number: number;
  status: TicketStatus;
  priorityReason: PriorityReason | null;
  orderAt: string;
  callCount: number;
  calledAt: string | null;
  weightKg: number | null;
  companionName: string | null;
  patientId: string;
  patientName: string;
  patientDob: string;
  allergyStatus: AllergyStatus;
  doctorId: string;
  doctorName: string;
  serviceName: string;
  startAt: string;
  checkedInAt: string | null;
  appointmentStatus: AppointmentStatus;
  source: Source;
  overbook: boolean;
  shiftId: string;
}

export interface ReasonBody {
  reason?: string | null;
}

export interface RefundBody {
  method?: Method | null;
  bankRef?: string | null;
}

export interface Register {
  email?: string | null;
  phone?: string | null;
  password?: string | null;
  fullName?: string | null;
  dob?: string | null;
  gender?: Gender | null;
  consent: boolean;
}

export type Relation = 'SELF' | 'CHILD' | 'SPOUSE' | 'PARENT' | 'OTHER';

export interface ReplaceBody {
  form?: PrescriptionForm | null;
  reason?: string | null;
}

export interface Reply {
  text: string;
  cards: Card[];
  suggestions: string[];
  source: AssistantSource;
}

export interface Request {
  id: string;
  invoiceId: string;
  invoiceCode: string;
  patientName: string;
  kind: RequestKind;
  amount: number;
  reason: string;
  status: RequestStatus;
  requestedByName: string;
  requestedAt: string;
  decidedByName: string | null;
  decidedAt: string | null;
  decisionNote: string | null;
}

export interface RequestBodyDto {
  kind?: RequestKind | null;
  amount: number;
  reason?: string | null;
}

export type RequestKind = 'DISCOUNT' | 'REFUND';

export type RequestStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'EXECUTED';

export interface Reschedule {
  doctorId?: string | null;
  startAt?: string | null;
  expectedPrice?: number | null;
}

export interface ResetBody {
  token?: string | null;
  password?: string | null;
}

export interface Revenue {
  from: string | null;
  name: string | null;
  cash: number;
  transfer: number;
  refunded: number;
  net: number;
}

export interface RevenueReport {
  sum: Revenue;
  discounted: number;
  unpaid: number;
  periods: Revenue[];
  doctors: Revenue[];
  services: Revenue[];
}

export interface ReviewBody {
  stars: number;
  comment?: string | null;
}

export type Role = 'PATIENT' | 'RECEPTIONIST' | 'DOCTOR' | 'ADMIN';

export interface Room {
  id: string;
  code: string;
  name: string;
  kind: RoomKind;
  hidden: boolean;
}

export type RoomKind = 'EXAM' | 'LAB';

export interface RoomQueue {
  roomId: string;
  roomCode: string;
  roomName: string;
  shifts: ShiftInfo[];
  entries: QueueEntry[];
}

export interface Rules {
  autoConfirm: boolean;
  minLeadHours: number;
  maxAheadDays: number;
  maxUpcoming: number;
  confirmHours: number;
  noShowLimit: number;
  cancelHours: number;
  maxReschedules: number;
  walkInLimit: number;
  lateGraceMinutes: number;
  earlyCheckInMinutes: number;
  maxCalls: number;
  maxProfiles: number;
}

export interface SaveStaff {
  fullName?: string | null;
  email?: string | null;
  phone?: string | null;
  role?: Role | null;
  doctor?: StaffDoctor | null;
}

export interface Service {
  id: string;
  specialtyId: string | null;
  specialtyName: string | null;
  name: string;
  description: string | null;
  kind: ServiceKind;
  price: number;
  durationMin: number;
  hidden: boolean;
  itemIds: string[];
}

export type ServiceKind = 'EXAM' | 'PACKAGE' | 'ADDON';

export interface ServicePrice {
  serviceId: string;
  priceOverride: number | null;
}

export interface SessionBody {
  accessToken: string;
  expiresAt: string;
  me: Me;
}

export interface ShiftInfo {
  shiftId: string;
  roomId: string;
  doctorId: string;
  doctorName: string;
  startAt: string;
  endAt: string;
  delayMin: number;
  overbooked: number;
  walkInLimit: number;
}

export interface ShiftPlan {
  doctorId?: string | null;
  roomId?: string | null;
  from?: string | null;
  until?: string | null;
  weekdays?: DayOfWeek[] | null;
  start?: string | null;
  end?: string | null;
  slotMinutes: number;
  walkInLimit?: number | null;
}

export type ShiftStatus = 'DRAFT' | 'PUBLISHED' | 'RESOLVING' | 'CANCELLED';

export interface ShiftView {
  id: string;
  doctorId: string;
  doctorName: string;
  roomId: string;
  roomCode: string;
  workDate: string;
  startAt: string;
  endAt: string;
  slotMin: number;
  walkInLimit: number;
  status: ShiftStatus;
  delayMin: number;
  cutFrom: string | null;
  cancelReason: string | null;
  openSlots: number;
  heldSlots: number;
}

export interface SignedLink {
  url: string;
  expiresAt: string;
}

export type Source = 'ONLINE' | 'HOTLINE' | 'WALK_IN';

export interface Specialty {
  id: string;
  name: string;
  description: string | null;
  hidden: boolean;
}

export interface Staff {
  id: string;
  fullName: string;
  email: string;
  phone: string | null;
  role: Role;
  status: Status;
  doctor: StaffDoctor | null;
}

export interface StaffDoctor {
  doctorId: string | null;
  specialtyId: string;
  title: string | null;
  licenseNo: string;
  bio: string | null;
  practisingSince: number;
  services: ServicePrice[];
}

export type Status = 'INVITED' | 'ACTIVE' | 'DISABLED';

export interface Ticket {
  appointment: AppointmentView;
  qr: string | null;
  canReschedule: boolean;
  canCancel: boolean;
  changeBefore: string;
  reschedulesLeft: number;
  queue: Position | null;
}

export type TicketStatus = 'WAITING' | 'CALLED' | 'IN_ROOM' | 'WAITING_RESULT' | 'SKIPPED' | 'DONE' | 'CANCELLED';

export interface TransferBody {
  shiftId?: string | null;
}

export interface VerifyBody {
  email?: string | null;
  otp?: string | null;
}

export interface VisitReport {
  sum: Visits;
  cancelRate: number;
  noShowRate: number;
  periods: Visits[];
  doctors: Visits[];
}

export interface Visits {
  from: string | null;
  name: string | null;
  total: number;
  completed: number;
  cancelledByPatient: number;
  cancelledByClinic: number;
  noShow: number;
  walkIn: number;
}

export interface Vitals {
  temperature: number | null;
  pulse: number | null;
  systolic: number | null;
  diastolic: number | null;
  spo2: number | null;
  respiration: number | null;
  heightCm: number | null;
}

export interface WalkIn {
  patientId?: string | null;
  serviceId?: string | null;
  doctorId?: string | null;
  reason?: string | null;
  details?: CheckIn | null;
  allowOverbook: boolean;
}

export const account = {
  changePassword: (body: PasswordBody) => send<void>('PUT', `/account/password`, { body }),
  forgot: (body: ForgotBody) => send<void>('POST', `/auth/password/forgot`, { body }),
  login: (body: LoginBody) => send<SessionBody>('POST', `/auth/login`, { body }),
  logout: () => send<void>('POST', `/auth/logout`),
  me: () => send<Me>('GET', `/account`),
  refresh: () => send<SessionBody>('POST', `/auth/refresh`),
  register: (body: Register) => send<void>('POST', `/auth/register`, { body }),
  reset: (body: ResetBody) => send<void>('POST', `/auth/password/reset`, { body }),
  verify: (body: VerifyBody) => send<SessionBody>('POST', `/auth/verify`, { body }),
};

export const assistant = {
  chat: (body: ChatBody) => send<Reply>('POST', `/assistant/chat`, { body }),
  check: () => send<ModelStatus[]>('POST', `/admin/assistant/check`),
};

export const billing = {
  close: (body: CloseShift) => send<CashShift>('POST', `/desk/cash-shifts/current/close`, { body }),
  current: () => send<CurrentShift>('GET', `/desk/cash-shifts/current`),
  decide: (id: string, body: DecideBody) => send<Request>('POST', `/admin/requests/${id}/decide`, { body }),
  execute: (id: string, body: RefundBody) => send<Request>('POST', `/desk/requests/${id}/execute`, { body }),
  invoice: (id: string) => send<InvoiceDetail>('GET', `/desk/invoices/${id}`),
  invoices: (query: { status?: InvoiceStatus | null; from?: string | null; to?: string | null; q?: string | null; page?: number | null; size?: number | null } = {}) => send<Page<InvoiceSummary>>('GET', `/desk/invoices`, { query }),
  mine: (id: string) => send<InvoiceDetail>('GET', `/me/appointments/${id}/invoice`),
  ofAppointment: (id: string) => send<InvoiceDetail>('GET', `/desk/appointments/${id}/invoice`),
  open: (body: OpenBody) => send<CashShift>('POST', `/desk/cash-shifts`, { body }),
  pay: (id: string, key: string, body: PayBody) => send<InvoiceDetail>('POST', `/desk/invoices/${id}/payments`, { key, body }),
  receipt: (id: string) => send<Blob>('POST', `/desk/invoices/${id}/receipt`),
  request: (id: string, body: RequestBodyDto) => send<Request>('POST', `/desk/invoices/${id}/requests`, { body }),
  requests: (query: { status?: RequestStatus | null } = {}) => send<Request[]>('GET', `/desk/requests`, { query }),
  shifts: (query: { from: string; to: string }) => send<CashShift[]>('GET', `/desk/cash-shifts`, { query }),
};

export const booking = {
  affected: (id: string) => send<AppointmentView[]>('GET', `/desk/shifts/${id}/affected`),
  book: (key: string, body: Book) => send<Ticket>('POST', `/me/appointments`, { key, body }),
  bookByPhone: (key: string, body: Book) => send<AppointmentView>('POST', `/desk/appointments`, { key, body }),
  calls: () => send<CallTask[]>('GET', `/desk/calls`),
  cancel: (id: string, body: DeskCancelBody) => send<AppointmentView>('POST', `/desk/appointments/${id}/cancel`, { body }),
  cancelMine: (id: string, body: ReasonBody) => send<Ticket>('POST', `/me/appointments/${id}/cancel`, { body }),
  confirm: (id: string) => send<AppointmentView>('POST', `/desk/appointments/${id}/confirm`),
  finishCall: (id: string, body: CallBody) => send<void>('POST', `/desk/calls/${id}`, { body }),
  mine: () => send<Ticket[]>('GET', `/me/appointments`),
  myOpenings: (id: string, query: { from: string; to: string }) => send<Availability[]>('GET', `/me/appointments/${id}/openings`, { query }),
  openings: (id: string, query: { from: string; to: string }) => send<Availability[]>('GET', `/desk/appointments/${id}/openings`, { query }),
  reject: (id: string, body: ReasonBody) => send<AppointmentView>('POST', `/desk/appointments/${id}/reject`, { body }),
  reschedule: (id: string, body: Reschedule) => send<AppointmentView>('POST', `/desk/appointments/${id}/reschedule`, { body }),
  rescheduleMine: (id: string, body: Reschedule) => send<Ticket>('POST', `/me/appointments/${id}/reschedule`, { body }),
  search: (query: { from?: string | null; to?: string | null; status?: AppointmentStatus | null; q?: string | null; page?: number | null; size?: number | null } = {}) => send<Page<AppointmentView>>('GET', `/desk/appointments`, { query }),
  ticket: (id: string) => send<Ticket>('GET', `/me/appointments/${id}`),
};

export const catalog = {
  addHoliday: (body: Holiday) => send<CancelResult[]>('POST', `/admin/holidays`, { body }),
  addMedicine: (body: Medicine) => send<Medicine>('POST', `/admin/medicines`, { body }),
  addRoom: (body: Room) => send<Room>('POST', `/admin/rooms`, { body }),
  addService: (body: Service) => send<Service>('POST', `/admin/services`, { body }),
  addSpecialty: (body: Specialty) => send<Specialty>('POST', `/admin/specialties`, { body }),
  addStaff: (body: SaveStaff) => send<Staff>('POST', `/admin/staff`, { body }),
  allServices: () => send<Service[]>('GET', `/staff/services`),
  allSpecialties: () => send<Specialty[]>('GET', `/staff/specialties`),
  availability: (query: { service: string; doctor?: string | null; from: string; to: string }) => send<Availability[]>('GET', `/availability`, { query }),
  clinic: () => send<ClinicInfo>('GET', `/clinic`),
  deskAvailability: (query: { service: string; doctor?: string | null; from: string; to: string }) => send<Availability[]>('GET', `/desk/availability`, { query }),
  doctor: (id: string) => send<DoctorCard>('GET', `/doctors/${id}`),
  doctors: (query: { q?: string | null; specialty?: string | null; service?: string | null; priceMin?: number | null; priceMax?: number | null; date?: string | null } = {}) => send<DoctorCard[]>('GET', `/doctors`, { query }),
  editMedicine: (id: string, body: Medicine) => send<Medicine>('PUT', `/admin/medicines/${id}`, { body }),
  editRoom: (id: string, body: Room) => send<Room>('PUT', `/admin/rooms/${id}`, { body }),
  editService: (id: string, body: Service) => send<Service>('PUT', `/admin/services/${id}`, { body }),
  editSpecialty: (id: string, body: Specialty) => send<Specialty>('PUT', `/admin/specialties/${id}`, { body }),
  editStaff: (id: string, body: SaveStaff) => send<Staff>('PUT', `/admin/staff/${id}`, { body }),
  holidays: () => send<Holiday[]>('GET', `/holidays`),
  medicines: (query: { q?: string | null } = {}) => send<Medicine[]>('GET', `/staff/medicines`, { query }),
  reinvite: (id: string) => send<void>('POST', `/admin/staff/${id}/invite`),
  removeHoliday: (day: string) => send<void>('DELETE', `/admin/holidays/${day}`),
  rooms: () => send<Room[]>('GET', `/staff/rooms`),
  saveSettings: (body: ClinicSettings) => send<ClinicSettings>('PUT', `/admin/settings`, { body }),
  services: () => send<Service[]>('GET', `/services`),
  setActive: (id: string, body: ActiveBody) => send<void>('POST', `/admin/staff/${id}/active`, { body }),
  settings: () => send<ClinicSettings>('GET', `/admin/settings`),
  specialties: () => send<Specialty[]>('GET', `/specialties`),
  staff: () => send<Staff[]>('GET', `/admin/staff`),
};

export const clinical = {
  addOrder: (id: string, body: OrderBody) => send<Encounter>('POST', `/doctor/encounters/${id}/orders`, { body }),
  addendum: (id: string, body: AddendumBody) => send<Encounter>('POST', `/doctor/encounters/${id}/addenda`, { body }),
  adminEncounter: (id: string) => send<Encounter>('GET', `/admin/encounters/${id}`),
  attach: (id: string, file: File, query: { orderId?: string | null; reason?: string | null } = {}) => send<Encounter>('POST', `/doctor/encounters/${id}/files`, { file, query }),
  breakGlass: (patientId: string, body: ClinicalReasonBody) => send<GrantBody>('POST', `/admin/records/${patientId}/break-glass`, { body }),
  byAppointment: (id: string) => send<Encounter>('GET', `/doctor/appointments/${id}/encounter`),
  complete: (id: string, body: CompleteBody) => send<Encounter>('POST', `/doctor/encounters/${id}/complete`, { body }),
  deskPdf: (id: string) => send<Blob>('GET', `/desk/prescriptions/${id}/pdf`),
  deskPrescription: (id: string) => send<IdBody>('GET', `/desk/appointments/${id}/prescription`),
  doctorFile: (id: string) => send<SignedLink>('GET', `/doctor/files/${id}/link`),
  doctorPdf: (id: string) => send<Blob>('GET', `/doctor/prescriptions/${id}/pdf`),
  download: (id: string, query: { expires: number; signature: string }) => send<Blob>('GET', `/files/${id}`, { query }),
  encounter: (id: string) => send<Encounter>('GET', `/doctor/encounters/${id}`),
  followUps: () => send<FollowUp[]>('GET', `/me/follow-ups`),
  history: (id: string) => send<HistoryItem[]>('GET', `/doctor/patients/${id}/history`),
  medical: (id: string, body: MedicalNotes) => send<Encounter>('PUT', `/doctor/encounters/${id}/medical`, { body }),
  myFile: (id: string) => send<SignedLink>('GET', `/me/files/${id}/link`),
  myPdf: (id: string) => send<Blob>('GET', `/me/prescriptions/${id}/pdf`),
  orderStatus: (id: string, orderId: string, body: OrderStatusBody) => send<Encounter>('PUT', `/doctor/encounters/${id}/orders/${orderId}`, { body }),
  prescription: (id: string, body: PrescriptionForm) => send<Encounter>('PUT', `/doctor/encounters/${id}/prescription`, { body }),
  record: (patientId: string) => send<HistoryItem[]>('GET', `/admin/records/${patientId}`),
  replace: (id: string, body: ReplaceBody) => send<Encounter>('POST', `/doctor/prescriptions/${id}/replace`, { body }),
  result: (id: string) => send<Encounter>('GET', `/me/encounters/${id}`),
  saveNotes: (id: string, body: NotesBody) => send<Encounter>('PUT', `/doctor/encounters/${id}`, { body }),
  timeline: (id: string) => send<HistoryItem[]>('GET', `/me/patients/${id}/timeline`),
  unfinished: () => send<AppointmentView[]>('GET', `/doctor/unfinished`),
};

export const patient = {
  add: (body: AddProfile) => send<Profile>('POST', `/me/patients`, { body }),
  consent: (id: string, body: ConsentBody) => send<Profile>('POST', `/me/patients/${id}/consent`, { body }),
  hide: (id: string) => send<void>('DELETE', `/me/patients/${id}`),
  link: (id: string, body: CodeBody) => send<DeskProfile>('POST', `/desk/patients/${id}/link`, { body }),
  linkCode: () => send<LinkCode>('POST', `/me/link-codes`),
  medical: (id: string, body: MedicalNotes) => send<Profile>('PUT', `/me/patients/${id}/medical`, { body }),
  mine: () => send<Profile[]>('GET', `/me/patients`),
  register: (body: DeskPatient) => send<DeskProfile>('POST', `/desk/patients`, { body }),
  search: (query: { q: string }) => send<DeskProfile[]>('GET', `/desk/patients`, { query }),
  update: (id: string, body: PatientForm) => send<Profile>('PUT', `/me/patients/${id}`, { body }),
  updateAtDesk: (id: string, body: PatientForm) => send<DeskProfile>('PUT', `/desk/patients/${id}`, { body }),
};

export const reception = {
  awaitResult: (id: string) => send<QueueEntry>('POST', `/doctor/tickets/${id}/await-result`),
  board: () => send<BoardRoom[]>('GET', `/board`),
  callAgain: (id: string) => send<QueueEntry>('POST', `/doctor/tickets/${id}/recall`),
  callNext: () => send<QueueEntry>('POST', `/doctor/queue/call-next`),
  checkIn: (id: string, body: CheckIn) => send<QueueEntry>('POST', `/desk/appointments/${id}/check-in`, { body }),
  comeBack: (id: string) => send<QueueEntry>('POST', `/desk/tickets/${id}/return`),
  deskResultReady: (id: string) => send<QueueEntry>('POST', `/desk/tickets/${id}/result-ready`),
  leave: (id: string, body: LeaveBody) => send<void>('POST', `/desk/tickets/${id}/leave`, { body }),
  lookup: (query: { qr?: string | null; q?: string | null } = {}) => send<DeskLookup[]>('GET', `/desk/lookup`, { query }),
  myQueue: () => send<QueueEntry[]>('GET', `/doctor/queue`),
  prioritise: (id: string, body: PriorityBody) => send<QueueEntry>('POST', `/desk/tickets/${id}/priority`, { body }),
  queues: () => send<RoomQueue[]>('GET', `/desk/queue`),
  resultReady: (id: string) => send<QueueEntry>('POST', `/doctor/tickets/${id}/result-ready`),
  skip: (id: string) => send<QueueEntry>('POST', `/doctor/tickets/${id}/skip`),
  start: (id: string) => send<QueueEntry>('POST', `/doctor/tickets/${id}/start`),
  transfer: (id: string, body: TransferBody) => send<QueueEntry>('POST', `/desk/tickets/${id}/transfer`, { body }),
  walkIn: (key: string, body: WalkIn) => send<QueueEntry>('POST', `/desk/walk-ins`, { key, body }),
};

export const report = {
  all: (query: { stars?: number | null; page?: number | null; size?: number | null } = {}) => send<Page<AdminReview>>('GET', `/admin/reviews`, { query }),
  auditLog: (query: { from?: string | null; to?: string | null; action?: string | null; entity?: string | null; entityId?: string | null; actor?: string | null; page?: number | null; size?: number | null } = {}) => send<Page<AuditEntry>>('GET', `/admin/audit-logs`, { query }),
  doctorVisits: (query: { from: string; to: string; by?: Grouping | null }) => send<VisitReport>('GET', `/doctor/reports/visits`, { query }),
  hide: (id: string, body: HideBody) => send<void>('PUT', `/admin/reviews/${id}/hidden`, { body }),
  mine: (id: string) => send<MyReview>('GET', `/me/appointments/${id}/review`),
  ofDoctor: (id: string, query: { page?: number | null; size?: number | null } = {}) => send<Page<PublicReview>>('GET', `/doctors/${id}/reviews`, { query }),
  revenue: (query: { from: string; to: string; by?: Grouping | null }) => send<RevenueReport>('GET', `/admin/reports/revenue`, { query }),
  visits: (query: { from: string; to: string; by?: Grouping | null }) => send<VisitReport>('GET', `/admin/reports/visits`, { query }),
  write: (id: string, body: ReviewBody) => send<MyReview>('PUT', `/me/appointments/${id}/review`, { body }),
};

export const shift = {
  cancel: (id: string, body: CancelBody) => send<CancelResult>('POST', `/staff/shifts/${id}/cancel`, { body }),
  close: (id: string) => send<void>('POST', `/staff/shifts/${id}/close`),
  create: (body: CreateShifts) => send<string[]>('POST', `/staff/shifts`, { body }),
  delay: (id: string, body: DelayBody) => send<void>('POST', `/staff/shifts/${id}/delay`, { body }),
  discard: (id: string) => send<void>('DELETE', `/staff/shifts/${id}`),
  list: (query: { from: string; to: string; doctor?: string | null }) => send<ShiftView[]>('GET', `/staff/shifts`, { query }),
  preview: (body: ShiftPlan) => send<PlannedDay[]>('POST', `/staff/shifts/preview`, { body }),
  publish: (id: string) => send<void>('POST', `/staff/shifts/${id}/publish`),
};
