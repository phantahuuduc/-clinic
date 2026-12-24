/** P2-07 → “Mời số 7, vào phòng khám 2”. */
export const spoken = (label: string, room: string) => `Mời số ${Number(label.split('-').at(-1)?.replace(/\D/g, '') ?? 0)}, vào ${room.toLowerCase()}`;
