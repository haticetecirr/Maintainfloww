import { Link } from 'react-router-dom';
import { tr } from '../i18n/tr';

export default function NotFoundPage() {
  return (
    <section>
      <h1>{tr.notFound.title}</h1>
      <Link to="/">{tr.notFound.back}</Link>
    </section>
  );
}
