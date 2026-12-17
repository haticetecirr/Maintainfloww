// A colored label that always shows text, never color alone (NFR-10).
// tone: 'green' | 'red' | 'orange' | 'blue' | 'gray'
// StatusBadge and PriorityBadge of the work order modules can build on this component.
export default function Badge({ tone = 'gray', children }) {
  return <span className={`badge badge-${tone}`}>{children}</span>;
}
