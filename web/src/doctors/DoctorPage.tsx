import { useInfiniteQuery, useQuery } from '@tanstack/react-query';
import { Link, useParams } from 'react-router';
import { catalog, report } from '@/api/schema';
import { bookingLink } from '@/booking/slots';
import { vnd } from '@/lib/format';
import { dayOf, dmy } from '@/lib/time';
import { Avatar, Loaded } from '@/ui/Bits';
import { Rating, Stars } from '@/ui/Stars';

export function DoctorPage() {
  const { id = '' } = useParams();
  const doctor = useQuery({ queryKey: ['doctor', id], queryFn: () => catalog.doctor(id) });
  const reviews = useInfiniteQuery({
    queryKey: ['reviews', id],
    queryFn: ({ pageParam }) => report.ofDoctor(id, { page: pageParam, size: 10 }),
    initialPageParam: 0,
    getNextPageParam: (last) => ((last.page + 1) * last.size < last.total ? last.page + 1 : undefined),
  });
  const list = reviews.data?.pages.flatMap((p) => p.items) ?? [];
  return (
    <div className="page">
      <Loaded query={doctor}>{(d) => (
        <>
          <div className="ph wd">
            <Avatar name={d.fullName} />
            <div><h1>{d.title} {d.fullName}</h1><p>{d.specialtyName}, {d.yearsPractising} năm hành nghề <Rating value={d.rating} count={d.reviewCount} /></p></div>
          </div>
          <div className="two">
            <section className="box">
              <h2 className="h3">Dịch vụ và phí khám</h2>
              {d.bio && <p className="mute">{d.bio}</p>}
              <ul className="tl">{d.services.map((s) => (
                <li className="row sp" key={s.serviceId}>
                  <span><b>{s.name}</b><br /><span className="mute sm">{s.durationMin} phút, {vnd(s.price)}</span></span>
                  <Link className="b s" to={bookingLink({ service: s.serviceId, doctor: d.id })}>Chọn giờ khám</Link>
                </li>
              ))}</ul>
            </section>
            <section className="box">
              <h2 className="h3">Đánh giá của người bệnh</h2>
              {list.length === 0 && !reviews.isPending && <p className="mute">Chưa có đánh giá nào. Chỉ người đã khám với bác sĩ mới gửi được đánh giá.</p>}
              <ul className="tl">{list.map((r) => (
                <li key={r.at + r.author}><Stars value={r.stars} /> <b>{r.author}</b> <span className="mute sm">{dmy(dayOf(r.at))}</span>{r.comment && <p>{r.comment}</p>}</li>
              ))}</ul>
              {reviews.hasNextPage && <button type="button" className="b" disabled={reviews.isFetchingNextPage} onClick={() => void reviews.fetchNextPage()}>Xem thêm</button>}
            </section>
          </div>
        </>
      )}</Loaded>
    </div>
  );
}
