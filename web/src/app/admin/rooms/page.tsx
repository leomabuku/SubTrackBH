import { getAdminSession } from "@/lib/auth/session";
import { getDb } from "@/lib/db";
import { DataTable, EmptyState, PageHeader, StatusBadge } from "@/components/ui";
import { CreateRoomForm, RoomToggle } from "@/components/admin-forms";

export const dynamic = "force-dynamic";
export const metadata = { title: "Rooms" };

export default async function RoomsPage() {
  const session = await getAdminSession();
  if (!session) return null;
  const db = await getDb();

  const rooms = await db.query<{
    id: string;
    name: string;
    capacity: number;
    notes: string | null;
    is_active: boolean;
    occupant: string | null;
  }>(
    `SELECT r.id, r.name, r.capacity, r.notes, r.is_active,
            (SELECT STRING_AGG(s.full_name, ', ' ORDER BY s.full_name)
             FROM subscribers s WHERE s.room_id = r.id AND s.status = 'ACTIVE') AS occupant
     FROM rooms r
     WHERE r.business_id = $1
     ORDER BY r.is_active DESC, r.name`,
    [session.businessId]
  );

  return (
    <div>
      <PageHeader title="Rooms" subtitle="Physical rooms mapped to subscribers." />
      <div className="grid gap-6 lg:grid-cols-[1fr_380px]">
        <DataTable headers={["Room", "Capacity", "Current occupants", "Active", ""]}>
          {rooms.rows.length === 0 ? (
            <tr><td className="table-td" colSpan={5}><EmptyState message="No rooms yet — add one." /></td></tr>
          ) : (
            rooms.rows.map((r) => (
              <tr key={r.id}>
                <td className="table-td font-medium text-slate-900">{r.name}</td>
                <td className="table-td">{r.capacity}</td>
                <td className="table-td">{r.occupant ?? <span className="text-slate-400">empty</span>}</td>
                <td className="table-td"><StatusBadge status={r.is_active ? "ACTIVE" : "ARCHIVED"} /></td>
                <td className="table-td"><RoomToggle roomId={r.id} isActive={r.is_active} /></td>
              </tr>
            ))
          )}
        </DataTable>
        <CreateRoomForm />
      </div>
    </div>
  );
}