import { Erasures } from "@/features/privacy/erasures";
import { KeepDays } from "@/features/privacy/keep-days";

export default function PrivacyPage() {
  return (
    <div className="space-y-10">
      <KeepDays />
      <Erasures />
    </div>
  );
}
