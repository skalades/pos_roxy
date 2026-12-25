<?php

namespace App\Http\Controllers\Api\V1;

use App\Models\Attendance;
use App\Models\Branch;
use App\Services\AttendanceService;
use Carbon\Carbon;
use Illuminate\Http\Request;

class AttendanceController extends ApiController
{
    public function __construct(
        private AttendanceService $attendanceService
    ) {}

    public function index(Request $request)
    {
        $user = $request->user();
        $today = Carbon::today();
        $selectedDate = $request->input('date', $today->toDateString());

        $attendance = Attendance::select([
                'id',
                'user_id',
                'branch_id',
                'date',
                'clock_in_at',
                'clock_out_at',
                'clock_in_on_time',
                'clock_in_distance',
                'clock_out_distance',
                'late_minutes',
                'total_hours',
                'status',
            ])
            ->where('user_id', $user->id)
            ->where('date', $today->toDateString())
            ->first();

        $isManager = in_array($user->role, ['manager', 'admin', 'super_admin']);
        $isSuperAdmin = in_array($user->role, ['super_admin', 'admin']) || $user->can_access_all_branches;
        $allAttendances = [];
        $branches = [];

        if ($isManager) {
            $query = Attendance::select([
                    'id',
                    'user_id',
                    'branch_id',
                    'date',
                    'clock_in_at',
                    'clock_out_at',
                    'clock_in_on_time',
                    'clock_in_photo',
                    'clock_out_photo',
                    'late_minutes',
                    'total_hours',
                    'status',
                ])
                ->with(['user:id,name,avatar,branch_id', 'branch:id,name'])
                ->where('date', $selectedDate)
                ->orderBy('clock_in_at', 'desc');

            if (!$isSuperAdmin) {
                $query->where('branch_id', $user->branch_id);
            } else {
                $branches = Branch::orderBy('name')->get(['id', 'name']);
                if ($request->filled('branch_id')) {
                    $query->where('branch_id', $request->branch_id);
                }
            }

            $allAttendances = $query->limit(100)->get();
        }

        return $this->successResponse([
            'attendance' => $attendance,
            'branch' => $user->branch,
            'all_attendances' => $allAttendances,
            'is_admin' => $isManager,
            'is_super_admin' => $isSuperAdmin,
            'branches' => $branches,
            'filters' => [
                'branch_id' => $request->branch_id,
                'date' => $selectedDate,
            ],
        ]);
    }

    public function clockIn(Request $request)
    {
        $validated = $request->validate([
            'photo' => 'required|string',
            'latitude' => 'required|numeric',
            'longitude' => 'required|numeric',
        ]);

        try {
            $attendance = $this->attendanceService->processClockIn($request->user(), $validated);

            return $this->successResponse(['attendance' => $attendance], 'Absen masuk berhasil!');
        } catch (\Exception $e) {
            return $this->errorResponse($e->getMessage());
        }
    }

    public function clockOut(Request $request)
    {
        $validated = $request->validate([
            'photo' => 'required|string',
            'latitude' => 'required|numeric',
            'longitude' => 'required|numeric',
        ]);

        try {
            $attendance = $this->attendanceService->processClockOut($request->user(), $validated);

            return $this->successResponse(['attendance' => $attendance], 'Absen pulang berhasil! Terima kasih kerja kerasnya hari ini.');
        } catch (\Exception $e) {
            return $this->errorResponse($e->getMessage());
        }
    }
}
