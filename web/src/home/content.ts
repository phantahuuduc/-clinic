/** Các điểm dừng khi cuộn trang chủ; thứ tự khớp với máy quay trong walk3d.ts. */
export const STOPS = [
  { name: 'Quầy tiếp đón', still: 'quay', title: 'Đưa mã QR tại quầy', text: 'Lễ tân quét mã trên điện thoại của bạn, đối chiếu họ tên và ngày sinh, rồi cấp số thứ tự. Nên đến trước giờ hẹn 10 đến 15 phút.' },
  { name: 'Khu chờ', still: 'cho', title: 'Ngồi chờ trước cửa phòng', text: 'Màn hình cạnh mỗi cửa hiện số đang khám và số kế tiếp. Thẻ hẹn trên điện thoại cũng cho biết còn mấy người trước bạn.' },
  { name: 'Phòng khám', still: 'phong-1', title: 'Vào khám cùng bác sĩ', text: 'Bác sĩ đã thấy tiền sử dị ứng và các lần khám trước. Nếu cần siêu âm hay xét nghiệm, bạn quay lại phòng mà không phải lấy số mới.' },
  { name: 'Quầy thu phí', still: 'thu-phi', title: 'Thanh toán một lần', text: 'Phí khám và dịch vụ phát sinh nằm chung một phiếu. Trả tiền mặt hoặc quét mã chuyển khoản, nhận biên lai và đơn thuốc.' },
];

export const PREPARE = [
  ['Mang giấy tờ tùy thân', 'Đơn thuốc cần số định danh của người bệnh.'],
  ['Mang đơn thuốc cũ', 'Nếu bạn từng khám nơi khác.'],
  ['Nhịn ăn 8 giờ', 'Khi khám sức khỏe tổng quát hoặc đo đường huyết.'],
  ['Trẻ dưới 6 tuổi', 'Người lớn đi cùng, nhớ cân nặng gần nhất của bé.'],
] as const;

export const questions = (cancelHours: number): [string, string][] => [
  ['Đổi hoặc hủy lịch thế nào?', `Mở mục Lịch hẹn và tự đổi hoặc hủy trước giờ khám ${cancelHours} giờ. Mỗi lịch đổi giờ được một số lần giới hạn, thẻ hẹn ghi rõ còn mấy lần.`],
  ['Đến trễ thì sao?', 'Trễ dưới 15 phút, bạn vẫn giữ thứ tự theo giờ hẹn. Trễ hơn, bạn được xếp theo giờ đến quầy và vẫn được khám trong ca đó.'],
  ['Đặt cho cha mẹ hoặc con được không?', 'Được. Thêm hồ sơ người thân một lần, các lần sau chỉ cần chọn tên.'],
  ['Không đặt trước có khám được không?', 'Được, nếu bác sĩ còn giờ trống hoặc còn chỗ chèn trong ca. Khách chèn thêm đứng sau những người đang chờ.'],
  ['Ai xem được hồ sơ bệnh của tôi?', 'Bạn và bác sĩ đang khám cho bạn. Lễ tân chỉ thấy thông tin hành chính và cờ dị ứng. Chủ phòng khám muốn xem phải nhập lý do và bị ghi nhật ký.'],
];

const plainName = (name: string) => name.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();

const ICONS: [RegExp, string][] = [
  [/nhi/, 'M12 4.5c0-1.5 2.5-1.8 2.5-.2M9 12v.01M15 12v.01M9 15.5c1.7 1.5 4.3 1.5 6 0M4 12.5a8 8 0 1 0 16 0a8 8 0 1 0-16 0'],
  [/tai|mui|hong/, 'M7 9.5a5.5 5.5 0 1 1 10.500 2.2c-1 2.3-3 2.9-3.3 5.3-.3 2.2-1.6 3.7-3.6 3.7-2.1 0-3.500-1.6-3.500-3.6M10 10a2.500 2.500 0 1 1 4.200 1.8c-.9.9-1.7 1.2-1.7 2.6'],
  [/da|lieu/, 'M3 8c3-2 6 2 9 0s6-2 9 0M3 13h18M3 18h18M8 7V3M16 7V3'],
];
const STETHOSCOPE = 'M6 3H4.500v5.500a4.500 4.500 0 0 0 9 0V3H12M9 13v2.500a5 5 0 0 0 10 0V13M16.800 10.800a2.200 2.200 0 1 0 4.400 0a2.200 2.200 0 1 0-4.400 0';

export const specialtyIcon = (name: string) => ICONS.find(([test]) => test.test(plainName(name)))?.[1] ?? STETHOSCOPE;

/** Có bốn ảnh phòng; phòng khám mở thêm chuyên khoa thì quay vòng. */
export const roomPhoto = (index: number) => `/img/phong-${(index % 4) + 1}.webp`;
