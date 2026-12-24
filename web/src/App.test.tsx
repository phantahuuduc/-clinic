import { render, screen } from '@testing-library/react';
import { expect, test } from 'vitest';
import { App } from './App';

test('hiện tên phòng khám', () => {
  render(<App />);
  expect(screen.getByRole('heading', { name: 'Phòng khám Song Tử' })).toBeTruthy();
});
