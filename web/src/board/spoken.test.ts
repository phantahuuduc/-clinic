import { expect, test } from 'vitest';
import { spoken } from './spoken';

test('đọc số thứ tự thành câu', () => expect(spoken('P2-07', 'Phòng khám 2')).toBe('Mời số 7, vào phòng khám 2'));
