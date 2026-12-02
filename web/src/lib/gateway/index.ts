import type { GatewayAdapter } from "./types";
import { SimulatedGateway } from "./simulated";
import { DpoGateway } from "./dpo";

export * from "./types";
export { GatewayError, mapVerifyCode } from "./dpo";
export { SimulatedGateway } from "./simulated";
export { DpoGateway } from "./dpo";

export type GatewayMode = "simulated" | "dpo";

export function getGatewayMode(): GatewayMode {
  return process.env.PAYMENT_MODE?.trim().toLowerCase() === "dpo" ? "dpo" : "simulated";
}

export function getGateway(): GatewayAdapter {
  return getGatewayMode() === "dpo" ? new DpoGateway() : new SimulatedGateway();
}

/** Safe, client-displayable summary of gateway configuration (no secrets). */
export function gatewayStatus() {
  const mode = getGatewayMode();
  const endpoint = process.env.DPO_API_ENDPOINT?.trim() || "https://secure.3gdirectpay.com/API/v6/";
  const companyToken = process.env.DPO_COMPANY_TOKEN?.trim() || "";
  const usingPublicSandboxToken = companyToken
    .toUpperCase()
    .startsWith("7A9BC2CD-DE9F-4ABA");
  return {
    mode,
    provider: mode === "dpo" ? "DPO Pay by Network (v6)" : "Simulated checkout (built-in)",
    channels: ["MTN_MOMO", "AIRTEL_MONEY", "ZAMTEL", "CARD"],
    dpoConfigured: companyToken.length > 0,
    dpoUsingPublicSandboxCredentials: usingPublicSandboxToken,
    apiEndpoint: endpoint,
  };
}