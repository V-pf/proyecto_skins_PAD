import type { Rank } from "../../lib/stats/types";
import { money, number } from "../../lib/stats/format";
export function RankingList({ items }: { items: Rank[] }) {
  return (
    <ol className="stats-ranking">
      {items.map((rank, index) => (
        <li key={rank.key}>
          <span className="stats-rank-number">{index + 1}</span>
          {rank.image && <img src={rank.image} alt="" loading="lazy" width={48} height={40} />}
          <div>
            <strong>{rank.label}</strong>
            <span>
              {number(rank.units)} {rank.units === 1 ? "skin" : "skins"}
            </span>
          </div>
          <b>
            {money(rank.income)}
            <small>sin comisión</small>
          </b>
        </li>
      ))}
    </ol>
  );
}
