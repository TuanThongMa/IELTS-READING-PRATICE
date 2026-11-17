import { useEffect, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { api } from "../../api";
import styles from "./ReadingHistory.module.css";

type Passage = { id: number; title: string; partNumber: number };
type Test = { id: number; title: string };
type Filters = { passages: Passage[]; tests: Test[] };
type Entry = {
  attemptId: number;
  type: "PASSAGE" | "FULL_TEST";
  contentId: number;
  title: string;
  partNumber: number | null;
  submittedAt: string;
  mode: "PRACTICE" | "REAL_TEST";
  elapsedSeconds?: number | null;
  correct: number;
  total: number;
  accuracy: number;
  band: string | null;
};
type History = { entries: Entry[]; page: number; hasMore: boolean };

function formatDuration(totalSeconds: number | null | undefined) {
  if (typeof totalSeconds !== "number" || !Number.isFinite(totalSeconds) || totalSeconds < 0) return "—";
  const minutes = Math.floor(totalSeconds / 60).toString().padStart(2, "0");
  const seconds = (Math.floor(totalSeconds) % 60).toString().padStart(2, "0");
  return `${minutes}:${seconds}`;
}

export function ReadingHistory() {
  const [params, setParams] = useSearchParams();
  const passageId = params.get("passageId") || "";
  const testId = params.get("testId") || "";
  const selectedFilter = passageId ? `passage:${passageId}` : testId ? `test:${testId}` : "";
  const [passages, setPassages] = useState<Passage[]>([]);
  const [tests, setTests] = useState<Test[]>([]);
  const [filterError, setFilterError] = useState(false);
  const [history, setHistory] = useState<History | null>(null);
  const [page, setPage] = useState(0);
  const [status, setStatus] = useState("loading");

  useEffect(() => {
    let active = true;
    api("/api/reading/history/filters")
      .then(async response => {
        if (!response.ok) throw new Error();
        const data = await response.json() as Filters;
        if (active) {
          setPassages(data.passages);
          setTests(data.tests);
        }
      })
      .catch(() => { if (active) setFilterError(true); });
    return () => { active = false; };
  }, []);

  useEffect(() => {
    let active = true;
    setStatus("loading");
    setHistory(null);
    const query = new URLSearchParams({ page: String(page) });
    if (passageId) query.set("passageId", passageId);
    if (testId) query.set("testId", testId);
    api(`/api/reading/history?${query}`)
      .then(async response => {
        if (!response.ok) throw new Error();
        const data = await response.json() as History;
        if (active) { setHistory(data); setStatus("ready"); }
      })
      .catch(() => { if (active) setStatus("error"); });
    return () => { active = false; };
  }, [passageId, testId, page]);

  function changeFilter(value: string) {
    setPage(0);
    if (value.startsWith("passage:")) setParams({ passageId: value.slice("passage:".length) });
    else if (value.startsWith("test:")) setParams({ testId: value.slice("test:".length) });
    else setParams({});
  }

  return <main className={styles.page}>
    <Link to="/reading">← Danh sách Reading</Link>
    <header className={styles.heading}>
      <h1>Lịch sử làm bài</h1>
      <p>Các lượt passage và full test đã nộp, mới nhất trước.</p>
    </header>
    <label className={styles.filter}>Lọc theo bài
      <select value={selectedFilter} disabled={filterError} onChange={event => changeFilter(event.target.value)}>
        <option value="">Tất cả passage và full test</option>
        <optgroup label="Passage">
          {passages.map(passage => <option key={passage.id} value={`passage:${passage.id}`}>Passage {passage.partNumber} — {passage.title}</option>)}
        </optgroup>
        <optgroup label="Full test">
          {tests.map(test => <option key={test.id} value={`test:${test.id}`}>{test.title}</option>)}
        </optgroup>
      </select>
    </label>
    {filterError && <p role="alert">Không thể tải danh sách bài để lọc lịch sử. Hãy tải lại trang.</p>}
    {status === "loading" ? <p role="status">Đang tải lịch sử...</p>
      : status === "error" ? <p role="alert">Không thể tải lịch sử. Hãy tải lại trang.</p>
        : history?.entries.length === 0 ? <p>Chưa có lượt làm bài đã nộp trong mục này.</p>
          : <>
            <div className={styles.tableWrap}>
              <table>
                <thead><tr><th scope="col">Bài đọc</th><th scope="col">Thời gian nộp</th><th scope="col">Chế độ</th><th scope="col">Câu đúng</th><th scope="col">Tỉ lệ đúng</th><th scope="col">Band</th><th scope="col">Thời lượng</th><th scope="col"><span className={styles.srOnly}>Kết quả</span></th></tr></thead>
                <tbody>{history?.entries.map(entry => <tr key={`${entry.type}-${entry.attemptId}`}>
                  <th scope="row"><span className={styles.part}>{entry.type === "FULL_TEST" ? "Full test" : `Passage ${entry.partNumber}`}</span><br />{entry.title}</th>
                  <td>{new Date(entry.submittedAt).toLocaleString("vi-VN")}</td>
                  <td>{entry.mode === "REAL_TEST" ? "Thi thật" : "Luyện tập"}</td>
                  <td>{entry.correct}/{entry.total}</td>
                  <td>{Number(entry.accuracy.toFixed(1))}%</td>
                  <td>{entry.band ?? "—"}</td>
                  <td>{formatDuration(entry.elapsedSeconds)}</td>
                  <td><Link to={entry.type === "FULL_TEST" ? `/reading/tests/attempts/${entry.attemptId}/result` : `/reading/attempts/${entry.attemptId}/result`}>Xem kết quả</Link></td>
                </tr>)}</tbody>
              </table>
            </div>
            <div className={styles.pagination}>
              <button type="button" disabled={page === 0} onClick={() => setPage(page - 1)}>Trang trước</button>
              <span>Trang {page + 1}</span>
              <button type="button" disabled={!history?.hasMore} onClick={() => setPage(page + 1)}>Trang sau</button>
            </div>
          </>}
  </main>;
}
