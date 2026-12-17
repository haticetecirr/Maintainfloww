import { tr } from '../i18n/tr';

export default function ForbiddenPage() {
  return (
    <section>
      <h1>{tr.forbidden.title}</h1>
      <p className="muted">{tr.forbidden.text}</p>
    </section>
  );
}
