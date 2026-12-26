export interface Colleague {
  userId: string;
  name: string;
  email: string;
  roles: string[];
  isActive: boolean;
  hasChosenPassword: boolean;
}

export interface PeopleView {
  isManagedHere: boolean;
  people: Colleague[];
}

/** What each role may do, in the order of growing rights. */
export const ROLES: { name: string; title: string; text: string }[] = [
  { name: "builder", title: "Builder", text: "Makes agents and tests them" },
  { name: "manager", title: "Manager", text: "Says yes or no to actions, and lets agents work alone" },
  { name: "admin", title: "Admin", text: "Connects apps, manages people, limits and rules" },
];
