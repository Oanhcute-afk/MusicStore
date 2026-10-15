import { Navigate } from 'react-router-dom';

// Backward compatible links redirect to the unified AI assistant.
export default function SemanticSearch() {
  return <Navigate to="/ai" replace />;
}
