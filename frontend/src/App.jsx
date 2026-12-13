import { lazy, Suspense } from 'react';
import { BrowserRouter, Navigate, Outlet, Route, Routes } from 'react-router-dom';
import { AuthProvider, homePathFor, useAuth } from './auth.jsx';
import Layout from './components/Layout.jsx';
import { Spinner, ToastProvider } from './components/ui.jsx';
import Landing from './pages/Landing.jsx';
import Login from './pages/Login.jsx';
import Notifications from './pages/Notifications.jsx';
import Register from './pages/Register.jsx';
import BusinessHome from './pages/business/BusinessHome.jsx';
import BusinessProfile from './pages/business/BusinessProfile.jsx';
import NewShift from './pages/business/NewShift.jsx';
import Payments from './pages/business/Payments.jsx';
import ShiftManage from './pages/business/ShiftManage.jsx';
import Availability from './pages/student/Availability.jsx';
import Browse from './pages/student/Browse.jsx';
import Earnings from './pages/student/Earnings.jsx';
import MyShifts from './pages/student/MyShifts.jsx';
import ShiftDetail from './pages/student/ShiftDetail.jsx';
import StudentHome from './pages/student/StudentHome.jsx';
import StudentProfile from './pages/student/StudentProfile.jsx';

// Big libraries (charts, camera scanner) load only when these pages are opened
const AdminDashboard = lazy(() => import('./pages/admin/AdminDashboard.jsx'));
const CheckIn = lazy(() => import('./pages/student/CheckIn.jsx'));

/** Logged-in area: one shared Layout (top bar, bottom nav, live notifications). */
function AppShell() {
  const { me } = useAuth();
  if (!me) return <Navigate to="/login" replace />;
  return (
    <Layout>
      <Suspense fallback={<Spinner />}>
        <Outlet />
      </Suspense>
    </Layout>
  );
}

/** Sends users who open another role's page back to their own home. */
function RoleGate({ role }) {
  const { me } = useAuth();
  if (me.role !== role) return <Navigate to={homePathFor(me)} replace />;
  return <Outlet />;
}

function AppRoutes() {
  const { loading } = useAuth();
  if (loading) return <Spinner label="Opening ShiftMate…" />;
  return (
    <Routes>
      <Route path="/" element={<Landing />} />
      <Route path="/login" element={<Login />} />
      <Route path="/register" element={<Register />} />

      <Route element={<AppShell />}>
        <Route element={<RoleGate role="STUDENT" />}>
          <Route path="/student" element={<StudentHome />} />
          <Route path="/student/shifts" element={<Browse />} />
          <Route path="/student/shifts/:id" element={<ShiftDetail />} />
          <Route path="/student/my-shifts" element={<MyShifts />} />
          <Route path="/student/availability" element={<Availability />} />
          <Route path="/student/profile" element={<StudentProfile />} />
          <Route path="/student/earnings" element={<Earnings />} />
          <Route path="/student/checkin" element={<CheckIn />} />
        </Route>
        <Route element={<RoleGate role="BUSINESS" />}>
          <Route path="/business" element={<BusinessHome />} />
          <Route path="/business/shifts/new" element={<NewShift />} />
          <Route path="/business/shifts/:id" element={<ShiftManage />} />
          <Route path="/business/payments" element={<Payments />} />
          <Route path="/business/profile" element={<BusinessProfile />} />
        </Route>
        <Route element={<RoleGate role="ADMIN" />}>
          <Route path="/admin" element={<AdminDashboard />} />
        </Route>
        <Route path="/notifications" element={<Notifications />} />
      </Route>

      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}

export default function App() {
  return (
    <BrowserRouter>
      <ToastProvider>
        <AuthProvider>
          <AppRoutes />
        </AuthProvider>
      </ToastProvider>
    </BrowserRouter>
  );
}
