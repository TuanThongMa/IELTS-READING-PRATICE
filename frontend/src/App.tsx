import { Component, useEffect, useState, type ErrorInfo, type FormEvent, type ReactNode } from "react";
import { Link, Navigate, Route, Routes, useLocation, useNavigate } from "react-router-dom";
import styles from "./features/auth/Auth.module.css";
import { AdminPage } from "./features/admin/AdminPage";
import { ReadingLibrary, ReadingPassage } from "./features/reading/ReadingPage";
import { ReadingResult } from "./features/reading/ReadingResult";
import { ReadingHistory } from "./features/reading/ReadingHistory";
import { ReadingTest, ReadingTestResult } from "./features/reading/ReadingTestPage";
import { HomePage } from "./features/home/HomePage";
import { ReadingDashboard } from "./features/home/ReadingDashboard";
import { VocabularyPage } from "./features/vocabulary/VocabularyPage";
import { ProfilePage } from "./features/account/ProfilePage";
import type { AccountUser } from "./components/AppHeader";
import { api } from "./api";

type User = AccountUser;
const emailPattern = /^[^\s@]+@[^\s@]+\.[^\s@]+$/u;

class ScreenErrorBoundary extends Component<{ children: ReactNode }, { hasError: boolean }> {
  state = { hasError: false };

  static getDerivedStateFromError() {
    return { hasError: true };
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    console.error("Reading screen failed to render", error, info.componentStack);
  }

  render() {
    if (this.state.hasError) {
      return <main className={styles.status} role="alert">
        <h1>Không thể hiển thị trang này</h1>
        <p>Hãy tải lại trang. Nếu lỗi vẫn còn, quay lại danh sách bài đọc để thử lại.</p>
        <p><button className={styles.primary} onClick={() => window.location.reload()}>Tải lại trang</button></p>
        <Link to="/reading">Quay lại danh sách bài đọc</Link>
      </main>;
    }
    return this.props.children;
  }
}

function AuthPage({ register, onSignedIn }: { register: boolean; onSignedIn: (user: User) => void }) {
  const [email, setEmail] = useState("");
  const [name, setName] = useState("");
  const [password, setPassword] = useState("");
  const [confirm, setConfirm] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState("");
  const [emailError, setEmailError] = useState("");
  const [busy, setBusy] = useState(false);
  const [challengeId, setChallengeId] = useState("");
  const [registered, setRegistered] = useState(false);
  const [code, setCode] = useState("");
  const [resendAt, setResendAt] = useState(0);
  const [now, setNow] = useState(Date.now);
  const [notice, setNotice] = useState("");
  const waitSeconds = Math.max(0, Math.ceil((resendAt - now) / 1000));
  useEffect(() => {
    if (!resendAt) return;
    const timer = window.setInterval(() => {
      const time = Date.now();
      setNow(time);
      if (time >= resendAt) setResendAt(0);
    }, 500);
    return () => window.clearInterval(timer);
  }, [resendAt]);

  function startCooldown(seconds: number) {
    const time = Date.now();
    setNow(time);
    setResendAt(time + seconds * 1000);
  }
  async function requestCode() {
    setBusy(true);
    setError("");
    setNotice("");
    try {
      const response = await api("/auth/register", "POST", { email: email.trim(), password, displayName: name });
      if (response.status === 429) {
        startCooldown(60);
        setError("Vừa có yêu cầu gửi mã đến email này. Vui lòng chờ trước khi gửi lại.");
      } else if (response.status === 409) {
        setChallengeId("");
        setEmailError("Email này đã được sử dụng. Bạn có thể đăng nhập.");
      } else if (!response.ok) {
        setError(response.status === 400 ? "Thông tin đăng ký chưa hợp lệ." : "Chưa thể gửi email xác nhận. Vui lòng thử lại.");
      } else {
        const result = await response.json() as { challengeId: string; resendAfterSeconds: number };
        setChallengeId(result.challengeId);
        setCode("");
        startCooldown(result.resendAfterSeconds);
        setNotice("Đã gửi mã xác nhận. Hãy kiểm tra cả mục thư rác.");
      }
    } catch { setError("Không thể kết nối tới máy chủ. Vui lòng thử lại."); }
    finally { setBusy(false); }
  }
  const navigate = useNavigate();
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError("");
    setEmailError("");
    if (!emailPattern.test(email.trim())) {
      setEmailError("Vui lòng nhập email hợp lệ, ví dụ: ban@example.com.");
      return;
    }
    if (register && !name.trim()) { setError("Vui lòng nhập tên hiển thị."); return; }
    if (!password) { setError("Vui lòng nhập mật khẩu."); return; }
    if (register && password !== confirm) { setError("Mật khẩu xác nhận chưa khớp."); return; }
    if (register && password.length < 8) { setError("Mật khẩu cần ít nhất 8 ký tự."); return; }
    if (new TextEncoder().encode(password).length > 72) { setError("Mật khẩu quá dài, vui lòng rút ngắn."); return; }
    if (register && !challengeId) {
      await requestCode();
      return;
    }
    if (challengeId && !/^[0-9]{6}$/.test(code)) { setError("Vui lòng nhập đủ 6 chữ số."); return; }
    setBusy(true);
    try {
      if (register) {
        const verification = await api("/auth/register/verify", "POST", { challengeId, code });
        if (!verification.ok) {
          const messages: Record<number, string> = {
            400: "Mã chưa đúng. Hãy kiểm tra lại email.",
            409: "Email đã có tài khoản. Bạn có thể đăng nhập.",
            410: "Mã đã hết hiệu lực hoặc đã được sử dụng. Bạn có thể đăng nhập hoặc yêu cầu mã mới.",
            429: "Bạn đã nhập sai 5 lần. Hãy yêu cầu mã mới.",
          };
          setNotice("");
          setError(messages[verification.status] ?? "Chưa thể xác nhận. Vui lòng thử lại.");
          return;
        }
        setPassword("");
        setConfirm("");
        setCode("");
        setResendAt(0);
        setRegistered(true);
        return;
      }
      const response = await api("/auth/sessions", "POST", { email, password });
      if (!response.ok) {
        setError(response.status === 401 ? "Email hoặc mật khẩu không đúng." : "Không thể đăng nhập lúc này. Vui lòng thử lại.");
        return;
      }
      onSignedIn(await response.json() as User);
      navigate("/", { replace: true });
    } catch { setError("Không thể kết nối tới máy chủ. Vui lòng thử lại."); }
    finally { setBusy(false); }
  }
  return <main className={styles.page}>
    <header className={styles.header}><Link to="/" className={styles.brand}><span className={styles.brandMark}>R</span> IELTS Reading Practice</Link></header>
    <div className={styles.layout}>
      <section className={styles.intro} aria-label="Giới thiệu">
        <div className={styles.readingMark} aria-hidden="true"><span>Reading</span><span>01 / 03</span><i /><i /><i /><i /></div>
        <h1>Luyện IELTS Reading<br />theo tiến độ của bạn.</h1>
        <p>Làm bài, xem kết quả và theo dõi quá trình học của bạn trong một không gian tập trung.</p>
      </section>
      {registered ? <section className={styles.panel}>
        <h2>Đăng ký tài khoản thành công</h2>
        <Link autoFocus replace to="/login" className={`${styles.primary} ${styles.loginLink}`}>Trở về trang đăng nhập</Link>
      </section> : <section className={styles.panel}>
        <h2>{challengeId ? "Xác nhận email" : register ? "Tạo tài khoản" : "Đăng nhập"}</h2>
        <p className={styles.description}>{challengeId ? <>Nhập mã 6 chữ số đã gửi đến <strong>{email.trim()}</strong>. Mã có hiệu lực trong 10 phút.</> : register ? "Bắt đầu lưu lại quá trình luyện tập của bạn." : "Tiếp tục hành trình luyện đọc của bạn."}</p>
        <form onSubmit={submit} className={styles.form} noValidate>
          {challengeId ? <label>Mã xác nhận<input autoFocus key="code" inputMode="numeric" autoComplete="one-time-code" maxLength={6}
            value={code} onChange={e => setCode(e.target.value.replace(/[^0-9]/g, ""))} /></label> : <fieldset disabled={busy} className={styles.fields}>
            {register && <label>Tên hiển thị<input value={name} onChange={e => setName(e.target.value)} required maxLength={100} autoComplete="name" /></label>}
            <label>Email<input type="email" value={email} onChange={e => { setEmail(e.target.value); setEmailError(""); setResendAt(0); setError(""); }} required maxLength={254} autoComplete="email" aria-invalid={Boolean(emailError)} aria-describedby={emailError ? "email-error" : undefined} />{emailError && <span id="email-error" className={styles.fieldError} role="alert">{emailError}</span>}</label>
            <label>Mật khẩu<div className={styles.password}><input type={showPassword ? "text" : "password"} value={password} onChange={e => setPassword(e.target.value)} required minLength={register ? 8 : undefined} autoComplete={register ? "new-password" : "current-password"} /><button type="button" onClick={() => setShowPassword(!showPassword)} aria-label={showPassword ? "Ẩn mật khẩu" : "Hiện mật khẩu"}>{showPassword ? "Ẩn" : "Hiện"}</button></div></label>
            {register && <><p className={styles.hint}>Ít nhất 8 ký tự.</p><label>Xác nhận mật khẩu<input type={showPassword ? "text" : "password"} value={confirm} onChange={e => setConfirm(e.target.value)} required autoComplete="new-password" /></label></>}
          </fieldset>}
          {challengeId && notice && <p role="status" className={styles.hint}>{notice}</p>}
          {error && <p className={styles.error} role="alert">{error}</p>}
          <button className={styles.primary} disabled={busy || (register && !challengeId && waitSeconds > 0)}>{busy ? "Đang xử lý..." : challengeId ? "Xác nhận và tạo tài khoản" : register ? (waitSeconds ? `Gửi mã sau ${waitSeconds}s` : "Gửi mã xác nhận") : "Đăng nhập"}</button>
          {challengeId && <div className={styles.codeActions}>
            <button type="button" disabled={busy || waitSeconds > 0} onClick={requestCode}>{waitSeconds ? `Gửi lại sau ${waitSeconds}s` : "Gửi lại mã"}</button>
            <button type="button" disabled={busy} onClick={() => { setChallengeId(""); setCode(""); setError(""); setNotice(""); setResendAt(0); }}>Đổi email</button>
          </div>}
        </form>
        <p className={styles.switch}>{register ? "Đã có tài khoản?" : "Chưa có tài khoản?"} <Link to={register ? "/login" : "/register"}>{register ? "Đăng nhập" : "Đăng ký"}</Link></p>
      </section>}
    </div>
  </main>;
}

function AppRoutes({ user, setUser, setNetworkError }: { user: User | null; setUser: (user: User | null) => void; setNetworkError: (value: boolean) => void }) {
  async function logout() {
    try {
      const response = await api("/auth/sessions/current", "DELETE");
      if (response.ok || response.status === 401) setUser(null);
      else setNetworkError(true);
    } catch { setNetworkError(true); }
  }
  return <Routes>
    <Route path="/login" element={user ? <Navigate to="/" replace /> : <AuthPage key="login" register={false} onSignedIn={setUser} />} />
    <Route path="/register" element={user ? <Navigate to="/" replace /> : <AuthPage key="register" register onSignedIn={setUser} />} />
    <Route path="/" element={user ? <ReadingDashboard user={user} onLogout={logout} /> : <HomePage />} />
    <Route path="/admin" element={!user ? <Navigate to="/login" replace /> : user.role === "ADMIN" ? <AdminPage user={user} onLogout={logout} /> : <Navigate to="/" replace />} />
    <Route path="/profile" element={user ? <ProfilePage user={user} onUserUpdated={setUser} onLogout={logout} /> : <Navigate to="/login" replace />} />
    <Route path="/reading" element={<ReadingLibrary user={user} onLogout={logout} />} />
    <Route path="/reading/history" element={user ? <ReadingHistory /> : <Navigate to="/login" replace />} />
    <Route path="/vocabulary" element={user ? <VocabularyPage user={user} onLogout={logout} /> : <Navigate to="/login" replace />} />
    <Route path="/reading/passages/:id" element={user ? <ReadingPassage /> : <Navigate to="/login" replace />} />
    <Route path="/reading/attempts/:id/result" element={user ? <ReadingResult /> : <Navigate to="/login" replace />} />
    <Route path="/reading/tests/:id" element={user ? <ReadingTest /> : <Navigate to="/login" replace />} />
    <Route path="/reading/tests/attempts/:id/result" element={user ? <ReadingTestResult /> : <Navigate to="/login" replace />} />
    <Route path="*" element={<Navigate to="/" replace />} />
  </Routes>;
}

function GuardedRoutes(props: { user: User | null; setUser: (user: User | null) => void; setNetworkError: (value: boolean) => void }) {
  const location = useLocation();
  return <ScreenErrorBoundary key={location.pathname}><AppRoutes {...props} /></ScreenErrorBoundary>;
}

function App() {
  const [user, setUser] = useState<User | null>(null);
  const [loading, setLoading] = useState(true);
  const [networkError, setNetworkError] = useState(false);
  useEffect(() => {
    api("/me").then(async response => {
      if (response.ok) setUser(await response.json() as User);
      else if (response.status !== 401) setNetworkError(true);
    }).catch(() => setNetworkError(true)).finally(() => setLoading(false));
  }, []);
  if (loading) return <main className={styles.status}>Đang kiểm tra phiên đăng nhập...</main>;
  if (networkError) return <main className={styles.status}>Không thể kết nối tới máy chủ. Vui lòng tải lại trang.</main>;
  return <GuardedRoutes user={user} setUser={setUser} setNetworkError={setNetworkError} />;
}
export default App;
