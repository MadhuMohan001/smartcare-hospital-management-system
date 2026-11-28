export default function FormField({ id, label, error, ...inputProps }) {
  return (
    <label className="form-field" htmlFor={id}>
      <span>{label}</span>
      <input id={id} aria-invalid={Boolean(error)} aria-describedby={error ? `${id}-error` : undefined} {...inputProps} />
      {error && <small className="field-error" id={`${id}-error`}>{error}</small>}
    </label>
  );
}
