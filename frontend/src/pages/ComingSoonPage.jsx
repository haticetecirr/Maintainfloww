import { tr } from '../i18n/tr';

// Placeholder for pages that other modules will build. Replace the route element in App.jsx.
export default function ComingSoonPage({ title }) {
  return (
    <section>
      <h1>{title}</h1>
      <p className="muted">{tr.comingSoon.text}</p>
    </section>
  );
}
