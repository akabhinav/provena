import { Empty } from "@/components/ui/parts";

export default function NotFound() {
  return (
    <div className="p-8">
      <Empty title="This page does not exist">Use the menu, or press Ctrl K to find what you need.</Empty>
    </div>
  );
}
