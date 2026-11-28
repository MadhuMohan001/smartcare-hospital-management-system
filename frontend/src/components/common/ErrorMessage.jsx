export default function ErrorMessage({ children, onRetry }) {
  if (!children) return null;
  return (
    <div className="alert alert-error" role="alert">
      <span>{children}</span>
      {onRetry && <button className="button button-quiet" onClick={onRetry} type="button">Retry</button>}
    </div>
  );
}
