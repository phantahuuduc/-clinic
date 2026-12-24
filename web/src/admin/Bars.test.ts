import { expect, test } from 'vitest';
import { niceMax } from './Bars';

test('đỉnh trục là số tròn, không thấp hơn cột cao nhất', () => {
  expect([0, 1, 7, 12, 4_300_000, 5_000_000].map(niceMax)).toEqual([1, 1, 10, 20, 5_000_000, 5_000_000]);
});
