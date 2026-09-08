import { render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
vi.mock("./firebase",()=>({firebaseConfigured:false,auth:null}));
import App from "./App";

describe("SubTrack web shell",()=>{it("shows safe configuration guidance without Firebase public config",()=>{render(<App/>);expect(screen.getByText(/Web configuration required/i)).toBeInTheDocument();expect(screen.getByText("SubTrack BH")).toBeInTheDocument()})});
