import { useState, type FormEvent } from "react";
import { createUserWithEmailAndPassword, GoogleAuthProvider, OAuthProvider, sendEmailVerification, sendPasswordResetEmail, signInWithEmailAndPassword, signInWithPopup } from "firebase/auth";
import { auth } from "./firebase";

export function AuthPanel() {
  const [mode, setMode] = useState<"login" | "register">("login");
  const [email, setEmail] = useState(""); const [password, setPassword] = useState(""); const [message, setMessage] = useState(""); const [busy, setBusy] = useState(false);
  async function submit(event: FormEvent) {
    event.preventDefault(); if (!auth) return; setBusy(true); setMessage("");
    try {
      if (mode === "register") { const result = await createUserWithEmailAndPassword(auth, email.trim(), password); await sendEmailVerification(result.user); setMessage("Account created. Verify your email before continuing."); }
      else await signInWithEmailAndPassword(auth, email.trim(), password);
    } catch (error) { setMessage(error instanceof Error ? error.message : "Authentication failed"); } finally { setBusy(false); }
  }
  async function provider(kind: "google" | "apple") {
    if (!auth) return; setBusy(true); setMessage("");
    try { await signInWithPopup(auth, kind === "google" ? new GoogleAuthProvider() : new OAuthProvider("apple.com")); }
    catch (error) { setMessage(error instanceof Error ? error.message : "Provider sign-in failed"); } finally { setBusy(false); }
  }
  async function reset() { if (!auth || !email.trim()) return setMessage("Enter your email first."); await sendPasswordResetEmail(auth, email.trim()); setMessage("Password-reset email sent."); }
  return <main className="auth-shell"><section className="auth-hero"><span className="eyebrow">SUBTRACK BH 2.0</span><h1>Internet service, clearly managed.</h1><p>Subscriptions, payments, receipts, service access and support in one secure account.</p><div className="signal"><i/><i/><i/><i/></div></section><section className="auth-card"><div className="brand-mark">S</div><h2>{mode === "login" ? "Welcome back" : "Create your account"}</h2><p className="muted">Use the email linked to your SubTrack subscriber profile.</p><form onSubmit={submit}><label>Email<input type="email" value={email} onChange={(e)=>setEmail(e.target.value)} autoComplete="email" required/></label><label>Password<input type="password" value={password} onChange={(e)=>setPassword(e.target.value)} autoComplete={mode === "login" ? "current-password" : "new-password"} minLength={8} required/></label><button className="primary" disabled={busy}>{busy ? "Please wait…" : mode === "login" ? "Sign in" : "Create account"}</button></form><div className="divider"><span>or</span></div><button className="provider" onClick={()=>provider("google")} disabled={busy}>Continue with Google</button><button className="provider" onClick={()=>provider("apple")} disabled={busy || import.meta.env.VITE_APPLE_AUTH_ENABLED !== "true"}>Continue with Apple {import.meta.env.VITE_APPLE_AUTH_ENABLED !== "true" && "— setup required"}</button>{message && <p className="notice" role="status">{message}</p>}<div className="auth-links"><button className="link" onClick={()=>setMode(mode === "login" ? "register" : "login")}>{mode === "login" ? "Create account" : "Use existing account"}</button><button className="link" onClick={reset}>Forgot password?</button></div></section></main>;
}
