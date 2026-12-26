import { ReturnAddress } from "./connect-with-sign-in";
import { Field, Input, Select } from "@/components/ui/form";

const METHODS = {
  NONE: "No sign-in",
  API_KEY: "Key in a header",
  BEARER: "Token",
  OAUTH_CLIENT: "OAuth client",
  SIGN_IN: "I sign in at the app",
};

export interface Login {
  method: keyof typeof METHODS;
  header: string;
  tokenUrl: string;
  clientId: string;
  signInUrl: string;
  scope: string;
}

interface Props {
  login: Login;
  onLogin: (login: Login) => void;
  secret: string;
  onSecret: (secret: string) => void;
  isMcp: boolean;
}

/** How Provena proves to an app who it is. Each way needs other fields. */
export function LoginFields({ login, onLogin, secret, onSecret, isMcp }: Props) {
  const isSignIn = login.method === "SIGN_IN";
  const mayBeEmpty = isSignIn && isMcp;
  const field = (name: Exclude<keyof Login, "method">) => ({
    value: login[name],
    onChange: (event: { target: { value: string } }) => onLogin({ ...login, [name]: event.target.value }),
  });
  return (
    <>
      <div className="grid gap-4 sm:grid-cols-2">
        <Field label="Sign-in">
          <Select
            value={login.method}
            onChange={(event) => onLogin({ ...login, method: event.target.value as Login["method"] })}
          >
            {Object.entries(METHODS).map(([key, title]) => (
              <option key={key} value={key}>
                {title}
              </option>
            ))}
          </Select>
        </Field>
        {login.method !== "NONE" && (
          <Field label={isSignIn ? "Client secret, if the app gave one" : "Secret"}>
            <Input
              required={!isSignIn}
              type="password"
              autoComplete="off"
              value={secret}
              onChange={(event) => onSecret(event.target.value)}
            />
          </Field>
        )}
        {login.method === "API_KEY" && (
          <Field label="Header">
            <Input required {...field("header")} />
          </Field>
        )}
        {(login.method === "OAUTH_CLIENT" || isSignIn) && (
          <>
            <Field label="Client ID" hint={mayBeEmpty ? "Leave it empty if you have none" : undefined}>
              <Input required={!mayBeEmpty} {...field("clientId")} />
            </Field>
            <Field label="Address for tokens">
              <Input required={!mayBeEmpty} type="url" {...field("tokenUrl")} />
            </Field>
          </>
        )}
        {isSignIn && (
          <>
            <Field label="Address for signing in">
              <Input required={!mayBeEmpty} type="url" {...field("signInUrl")} />
            </Field>
            <Field label="Rights to ask for" hint="Scopes, with a space between them">
              <Input {...field("scope")} />
            </Field>
          </>
        )}
      </div>
      {isSignIn && <ReturnAddress />}
    </>
  );
}
