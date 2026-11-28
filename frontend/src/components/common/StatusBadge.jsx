import { formatStatus } from "../../utils/formatters";

export default function StatusBadge({ status }) {
  const className = status?.toLowerCase().replaceAll("_", "-") ?? "unknown";
  return <span className={`status-badge status-${className}`}>{formatStatus(status)}</span>;
}
