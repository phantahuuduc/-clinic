import { fireEvent, render } from '@testing-library/react';
import { expect, it } from 'vitest';
import { PersonTile, SpecialtyTile, TileBand } from './tiles';

const html = (node: React.ReactNode) => render(node).container.innerHTML;

it('mỗi người luôn nhận cùng một viên gạch', () => {
  const a = html(<PersonTile name="Lê Thị Minh Châu" letters="MC" />);
  expect(html(<PersonTile name="Lê Thị Minh Châu" letters="MC" />)).toBe(a);
  expect(html(<PersonTile name="Nguyễn Hoài An" letters="MC" />)).not.toBe(a);
});

it('chọn đúng viên gạch theo tên khoa, khoa lạ dùng hình trái tim', () => {
  const kind = (name: string) => render(<SpecialtyTile name={name} />).container.querySelector('svg')!.getAttribute('class');
  expect(['Nhi', 'Tai Mũi Họng', 'Da liễu', 'Nội tổng quát', 'Phục hồi'].map(kind)).toEqual(['stile sun', 'stile ear', 'stile skin', 'stile heartbeat', 'stile heartbeat']);
});

it('viên gạch xoay một nhịp khi rê chuột qua', () => {
  const { container } = render(<TileBand rows={1} />);
  const tile = container.querySelector('i')!;
  const before = Number(tile.dataset.r);
  fireEvent.pointerOver(tile);
  expect(Number(tile.dataset.r)).toBe(before + 90);
  fireEvent.pointerOver(tile);
  expect(Number(tile.dataset.r)).toBe(before + 90);
});
