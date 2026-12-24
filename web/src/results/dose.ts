import type { DrugLine } from '@/api/schema';

const TIMES = [['morning', 'sáng'], ['noon', 'trưa'], ['afternoon', 'chiều'], ['evening', 'tối']] as const;

/** “Sáng 1 viên, tối 0,5 viên. Uống sau ăn. Dùng 5 ngày.” */
export function doseText(d: DrugLine): string {
  const doses = TIMES.filter(([key]) => d[key] > 0).map(([key, name]) => `${name} ${d[key].toLocaleString('vi-VN')} ${d.unit}`).join(', ');
  return [doses && doses[0]!.toUpperCase() + doses.slice(1), d.instruction?.replace(/\.$/, ''), `Dùng ${d.days} ngày`].filter(Boolean).join('. ') + '.';
}
