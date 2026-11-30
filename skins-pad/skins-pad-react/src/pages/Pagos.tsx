import Operaciones from "./Operaciones";
import { useAuth } from "../context/AuthContext";

export default function Pagos() {
  const { usuario } = useAuth();

  if (usuario?.rol !== "admin") return null;
  return <Operaciones vista="excepciones" integrado />;
}
