/** Các điểm dừng khi cuộn trang chủ; thứ tự khớp với máy quay trong walk3d.ts. */
export const STOPS = [
  { name: 'Quầy tiếp đón', still: 'quay', title: 'Đưa mã QR tại quầy', text: 'Lễ tân quét mã trên điện thoại của bạn, đối chiếu họ tên và ngày sinh, rồi cấp số thứ tự. Nên đến trước giờ hẹn 10 đến 15 phút.' },
  { name: 'Khu chờ', still: 'cho', title: 'Ngồi chờ trước cửa phòng', text: 'Màn hình cạnh mỗi cửa hiện số đang khám và số kế tiếp. Thẻ hẹn trên điện thoại cũng cho biết còn mấy người trước bạn.' },
  { name: 'Phòng khám', still: 'phong-1', title: 'Vào khám cùng bác sĩ', text: 'Bác sĩ đã thấy tiền sử dị ứng và các lần khám trước. Nếu cần siêu âm hay xét nghiệm, bạn quay lại phòng mà không phải lấy số mới.' },
  { name: 'Quầy thu phí', still: 'thu-phi', title: 'Thanh toán một lần', text: 'Phí khám và dịch vụ phát sinh nằm chung một phiếu. Trả tiền mặt hoặc quét mã chuyển khoản, nhận biên lai và đơn thuốc.' },
];

export const PREPARE = [
  ['Giấy tờ tùy thân', 'Đơn thuốc cần số định danh của người bệnh.', 'M5 12h38v24H5zM12 20h9v9h-9zM26 20h11M26 25h11M26 30h6'],
  ['Đơn thuốc cũ', 'Nếu bạn từng khám nơi khác.', 'M12 5h18l7 7v31H12zM30 5v7h7M18 21h13M18 27h13M18 33h7'],
  ['Nhịn ăn 8 giờ', 'Khi khám sức khỏe tổng quát hoặc đo đường huyết.', 'M24 7a17 17 0 1 0 .1 0zM24 14v10l7 5'],
  ['Cân nặng của bé', 'Trẻ dưới 6 tuổi cần người lớn đi cùng.', 'M8 12h32l4 28H4zM24 12a7 7 0 1 1 .1 0zM15 26a10 10 0 0 1 18 0M24 26l4-5'],
] as const;

export const questions = (cancelHours: number): [string, string][] => [
  ['Đổi hoặc hủy lịch thế nào?', `Mở mục Lịch hẹn và tự đổi hoặc hủy trước giờ khám ${cancelHours} giờ. Mỗi lịch đổi giờ được một số lần giới hạn, thẻ hẹn ghi rõ còn mấy lần.`],
  ['Đến trễ thì sao?', 'Trễ dưới 15 phút, bạn vẫn giữ thứ tự theo giờ hẹn. Trễ hơn, bạn được xếp theo giờ đến quầy và vẫn được khám trong ca đó.'],
  ['Đặt cho cha mẹ hoặc con được không?', 'Được. Thêm hồ sơ người thân một lần, các lần sau chỉ cần chọn tên.'],
  ['Không đặt trước có khám được không?', 'Được, nếu bác sĩ còn giờ trống hoặc còn chỗ chèn trong ca. Khách chèn thêm đứng sau những người đang chờ.'],
  ['Ai xem được hồ sơ bệnh của tôi?', 'Bạn và bác sĩ đang khám cho bạn. Lễ tân chỉ thấy thông tin hành chính và cờ dị ứng. Chủ phòng khám muốn xem phải nhập lý do và bị ghi nhật ký.'],
];

/** Có bốn ảnh phòng; phòng khám mở thêm chuyên khoa thì quay vòng. */
export const roomPhoto = (index: number) => `/img/phong-${(index % 4) + 1}.webp`;
