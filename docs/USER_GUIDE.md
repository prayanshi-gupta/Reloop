# RELOOP User Guide

## Overview

RELOOP is a recycling rewards platform with three user roles:

1. **Customer** — recycles materials, earns points, redeems rewards
2. **Recycling Station Operator** — verifies submissions, credits points
3. **Admin** — manages staff, views analytics, generates reports

---

## Getting Started

### 1. Start the Application
```powershell
java -cp "out;lib/*" com.reloop.Main
```
Server starts on `http://localhost:8080`.

### 2. Open in Browser
- **Public Landing Page**: `http://localhost:8080/`
- **Customer Portal**: `http://localhost:8080/customer.html`
- **Operator Desk**: `http://localhost:8080/operator.html`
- **Admin Console**: `http://localhost:8080/admin.html`

### 3. Login
Use the demo account dropdown on the landing page, or enter credentials manually:

| Role | Email | Password |
|------|-------|----------|
| Customer | `customer@reloop.com` | `customer123` |
| Operator | `operator@reloop.com` | `operator123` |
| Admin | `admin@reloop.com` | `admin123` |

---

## Customer Portal (`customer.html`)

### Dashboard
- View your current points balance ("Your Points")
- View total recycled weight ("Total Recycled")
- View total submission count ("Total Submissions")
- See nearby recycling stations

### Submit Recycling
1. Click "Submit Recycling" in the sidebar or "+ Submit Recycling" button
2. Select a recycling station from the dropdown
3. Select a material category (e.g., Plastic Bottles, Paper, Cardboard)
4. Enter estimated quantity/weight
5. Click "Submit Drop-Off Request"
6. Your submission is created as **Pending** and appears in "Recent Submissions"

### My History
- View all your past submissions with date, material, weight, and status
- Statuses: **Pending** (awaiting verification), **Verified** (points credited), **Rejected** (not accepted)

### Wallet
- View your current point balance
- Click the Wallet nav item to see your balance in a toast notification

### Transaction History
- View all wallet transactions (points earned from verified submissions, points spent on redemptions)
- Each transaction shows date, type (EARNED/REDEEMED), points, description, and reference

### Rewards Catalog
- Browse available partner rewards (grocery vouchers, dining coupons, eco-friendly products, etc.)
- Each reward shows: name, partner business, description, category, points required, stock
- Click "Redeem" on a reward you can afford

### Redeem a Reward
1. Click "Redeem" on a reward card
2. Confirm the redemption in the modal (shows reward name, partner, points required, your balance)
3. Click "Confirm Redeem"
4. If you have sufficient points: voucher code is issued, points are deducted
5. If insufficient points: error message is shown

### My Redemptions
- View all your past redemptions with reward name, partner, points spent, voucher code, status, and date

### Leaderboard
- View the top recyclers ranked by total points
- Shows rank, customer name, email, points, and total submissions

---

## Operator Portal (`operator.html`)

### Dashboard
- View pending submissions at your assigned station
- View station information (name, hours, status)

### Pending Submissions
- View all submissions awaiting verification at your station
- Each submission shows: customer name, materials, weight
- Click "Verify" to load the submission into the verification form
- Click "Reject" to reject with a reason

### Verification Form
1. Select a submission from the pending queue (or it auto-loads the first one)
2. The submission ID and material are pre-filled
3. Enter the measured weight/quantity
4. Points preview updates automatically (quantity × points per unit)
5. Add optional notes
6. Click "Confirm & Credit Points" to verify and credit the customer's wallet
7. Or click "Reject Submission" to reject with a reason

### Verification History
- Click "Verification History" in the sidebar to view your past verification/rejection actions
- Shows date, submission ID, action (Verified/Rejected), points awarded, and details

---

## Admin Console (`admin.html`)

### Dashboard
- View key platform metrics: total users, stations, quantity recycled (kg), points distributed
- View collection trend chart
- View station performance (verification percentage, points)
- View recent activity feed

### Users / Staff Management
- **Users tab**: View all registered platform accounts with name, email, role, assigned station, registration date
- **Staff Management section**: Create, edit, and delete station staff members
  - Click "+ Add Staff Member" to create a new staff record
  - Click "Edit" on a staff row to modify details
  - Click "Delete" to remove a staff member
  - Each staff member has: name, role title, station, phone, shift info, active status

### Analytics
- **Leaderboard section**: View top recyclers ranked by points
- Click "Refresh" to reload leaderboard data from the server

### CSV Report Generation
- **Reports section**: Generate CSV reports for administrative analysis
- Select a report type: Submissions, Leaderboard, Redemptions, Monthly Statistics
- Click "Generate Report"
- Report is generated in the background on the server
- Check the server console for the saved CSV file path (e.g., `reports/reloop_submissions_20261217_120000.csv`)

### Submission Monitoring
- **Submission Monitoring section**: View recent submissions across all stations
- Shows submission ID, customer, station, material, quantity, status, and date
- Click "Refresh" to reload

### Other Admin Functions (via API)
- Toggle user active/inactive status
- Update material points per unit and active status
- Update station status (ACTIVE/MAINTENANCE/INACTIVE)
- Create and update rewards catalog

---

## Demo Workflow (End-to-End)

### Scenario: Customer recycles, operator verifies, customer redeems

1. **Customer** logs in as `customer@reloop.com` / `customer123`
2. **Customer** submits 10 Plastic Bottles at GreenMart Central Station
3. **Customer** sees submission as "Pending" in Recent Submissions
4. **Operator** logs in as `operator@reloop.com` / `operator123`
5. **Operator** sees the pending submission in the queue
6. **Operator** verifies with measured quantity 10.0 → 20 points credited
7. **Customer** sees wallet balance increased by 20 points
8. **Customer** browses rewards, finds a 150-point grocery voucher
9. **Customer** redeems (if they have 150+ points)
10. **Customer** receives voucher code, points deducted, redemption appears in history

---

## Troubleshooting

| Issue | Solution |
|-------|----------|
| "Database connection error" | Verify MySQL is running and `config/db.properties` has correct password |
| "Authentication required" | Log in first via the landing page |
| "Administrator privilege required" | You need an Admin account to access admin endpoints |
| "Insufficient wallet balance" | Earn more points by recycling verified submissions |
| "Reward is out of stock" | Select a different reward with available stock |
| Page shows default/sample data | The backend may not be running; start `com.reloop.Main` |
| CSV report not found | Check the server console output for the generated file path |

---

## Security Notes

- Passwords are stored as PBKDF2WithHmacSHA256 hashes with per-password salt (`salt:hash` format)
- Sessions use UUID tokens stored in memory (lost on server restart)
- All API endpoints require Bearer token authentication (except public auth and stats)
- Role-based access control: Customer, Operator, Admin endpoints are enforced
- No regular expressions are used anywhere in the codebase
- Database credentials are in `config/db.properties` (not committed with hardcoded passwords)
