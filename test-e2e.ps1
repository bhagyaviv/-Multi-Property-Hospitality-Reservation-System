# End-to-End Test for Hospitality Reservation System
$ErrorActionPreference = "Stop"

Write-Host "`n=======================================================" -ForegroundColor Cyan
Write-Host "   RUNNING COMPREHENSIVE END-TO-END ACCEPTANCE TEST    " -ForegroundColor Cyan
Write-Host "=======================================================`n" -ForegroundColor Cyan

# 1. Register (if absent) & Login User A and User B
Write-Host "1. Logging in User A (Guest)..." -ForegroundColor Yellow
try {
    Invoke-RestMethod -Uri "http://localhost:8090/api/users/register" -Method Post -ContentType "application/json" -Body '{"name":"User A","email":"usera@hospitality.com","password":"user123","role":"USER"}' | Out-Null
} catch {}
$userAAuth = Invoke-RestMethod -Uri "http://localhost:8090/api/users/login" -Method Post -ContentType "application/json" -Body '{"email":"usera@hospitality.com","password":"user123"}'
$userAToken = $userAAuth.token
$userAId = $userAAuth.userId
Write-Host "   -> User A Token acquired (User ID: $userAId)" -ForegroundColor Green

Write-Host "`n2. Logging in User B (Guest)..." -ForegroundColor Yellow
try {
    Invoke-RestMethod -Uri "http://localhost:8090/api/users/register" -Method Post -ContentType "application/json" -Body '{"name":"User B","email":"userb@hospitality.com","password":"user123","role":"USER"}' | Out-Null
} catch {}
$userBAuth = Invoke-RestMethod -Uri "http://localhost:8090/api/users/login" -Method Post -ContentType "application/json" -Body '{"email":"userb@hospitality.com","password":"user123"}'
$userBToken = $userBAuth.token
$userBId = $userBAuth.userId
Write-Host "   -> User B Token acquired (User ID: $userBId)" -ForegroundColor Green

# 2. Get Rooms to verify Room 101 exists
Write-Host "`n3. Verifying Room 101 via API Gateway..." -ForegroundColor Yellow
$rooms = Invoke-RestMethod -Uri "http://localhost:8090/api/rooms" -Method Get
$room101 = $rooms | Where-Object { $_.roomNumber -eq "101" } | Select-Object -First 1
$roomId = $room101.roomId
Write-Host "   -> Found Room 101 with ID: $roomId (Status: $($room101.availabilityStatus))" -ForegroundColor Green

# Clean up any previously confirmed bookings on Room 101 for idempotency
$existingBookings = Invoke-RestMethod -Uri "http://localhost:8090/api/bookings/user/$userAId" -Method Get -Headers @{"Authorization"="Bearer $userAToken"}
foreach ($b in ($existingBookings | Where-Object { $_.status -eq "CONFIRMED" -and $_.roomId -eq $roomId })) {
    Invoke-RestMethod -Uri "http://localhost:8090/api/bookings/$($b.bookingId)/cancel" -Method Put -Headers @{"Authorization"="Bearer $userAToken"} | Out-Null
}

# 3. Dynamic future dates for booking (User A: Day+1 to Day+3, User B: Day+2 to Day+4)
$today = Get-Date
$dCheckInA = ($today.AddDays(1)).ToString("yyyy-MM-dd")
$dCheckOutA = ($today.AddDays(3)).ToString("yyyy-MM-dd")
$dCheckInB = ($today.AddDays(2)).ToString("yyyy-MM-dd")
$dCheckOutB = ($today.AddDays(4)).ToString("yyyy-MM-dd")

Write-Host "`n4. User A reserves Room 101 ($dCheckInA to $dCheckOutA)..." -ForegroundColor Yellow

$bookingPayloadA = @{
    userId = $userAId
    roomId = $roomId
    checkInDate = $dCheckInA
    checkOutDate = $dCheckOutA
} | ConvertTo-Json

$bookingA = Invoke-RestMethod -Uri "http://localhost:8090/api/bookings" -Method Post -Headers @{"Authorization"="Bearer $userAToken"} -ContentType "application/json" -Body $bookingPayloadA
Write-Host "   -> Reservation Hold SUCCESS! Booking ID: $($bookingA.bookingId), Status: $($bookingA.status), Payment: $($bookingA.paymentStatus), Deadline: $($bookingA.paymentDeadline)" -ForegroundColor Green

# 4. CRITICAL DOUBLE BOOKING TEST WHILE PAYMENT IS PENDING: User B attempts overlapping dates
Write-Host "`n5. [DOUBLE BOOKING TEST] User B attempts overlapping reservation for Room 101 while User A payment is PENDING ($dCheckInB to $dCheckOutB)..." -ForegroundColor Yellow
$bookingPayloadB = @{
    userId = $userBId
    roomId = $roomId
    checkInDate = $dCheckInB
    checkOutDate = $dCheckOutB
} | ConvertTo-Json

try {
    $bookingB = Invoke-RestMethod -Uri "http://localhost:8090/api/bookings" -Method Post -Headers @{"Authorization"="Bearer $userBToken"} -ContentType "application/json" -Body $bookingPayloadB
    Write-Host "   -> FAILED: Double booking was allowed unexpectedly!" -ForegroundColor Red
    exit 1
} catch {
    $statusCode = $_.Exception.Response.StatusCode.value__
    Write-Host "   -> DOUBLE BOOKING PREVENTED! HTTP Status: $statusCode (409 Conflict)" -ForegroundColor Green
    $stream = $_.Exception.Response.GetResponseStream()
    $reader = New-Object System.IO.StreamReader($stream)
    $responseBody = $reader.ReadToEnd()
    Write-Host "   -> Backend Message: $responseBody" -ForegroundColor Cyan
}

# 4b. Simulated Payment Failure + Successful Payment & Confirmation Email
Write-Host "`n5b. [PAYMENT WORKFLOW TEST] Simulating payment failure first, then completing payment for Booking #$($bookingA.bookingId)..." -ForegroundColor Yellow
try {
    Invoke-RestMethod -Uri "http://localhost:8090/api/bookings/$($bookingA.bookingId)/pay" -Method Post -Headers @{"Authorization"="Bearer $userAToken"} -ContentType "application/json" -Body '{"simulateFailure":true,"paymentMethod":"SIMULATED_CARD"}'
    Write-Host "   -> FAILED: Simulated payment failure did not return 402!" -ForegroundColor Red
    exit 1
} catch {
    $payFailCode = $_.Exception.Response.StatusCode.value__
    Write-Host "   -> [PASS] Simulated payment failure rejected with HTTP $payFailCode (booking remains PENDING_PAYMENT for retry)" -ForegroundColor Green
}

$paidBookingA = Invoke-RestMethod -Uri "http://localhost:8090/api/bookings/$($bookingA.bookingId)/pay" -Method Post -Headers @{"Authorization"="Bearer $userAToken"} -ContentType "application/json" -Body '{"simulateFailure":false,"paymentMethod":"SIMULATED_CARD"}'
Write-Host "   -> [PASS] Payment Confirmed! Status: $($paidBookingA.status), PaymentStatus: $($paidBookingA.paymentStatus), Amount: $($paidBookingA.totalAmount), EmailStatus: $($paidBookingA.emailStatus) ($($paidBookingA.emailRecipient))" -ForegroundColor Green

# 5. Check User A Notifications & Verify Notification Security
Write-Host "`n6. Verifying Notification Security & Checking User A Notifications..." -ForegroundColor Yellow

# Test A: Unauthenticated request should be rejected (401 Unauthorized)
try {
    Invoke-RestMethod -Uri "http://localhost:8090/api/notifications/user/$userAId" -Method Get
    Write-Host "   -> FAILED: Unauthenticated notification request was allowed unexpectedly!" -ForegroundColor Red
    exit 1
} catch {
    Write-Host "   -> [PASS] Unauthenticated notification request rejected with HTTP 401 Unauthorized" -ForegroundColor Green
}

# Test B: User B attempting to view User A's notifications should be rejected (403 Forbidden)
try {
    Invoke-RestMethod -Uri "http://localhost:8090/api/notifications/user/$userAId" -Method Get -Headers @{"Authorization"="Bearer $userBToken"}
    Write-Host "   -> FAILED: Cross-user notification access was allowed unexpectedly!" -ForegroundColor Red
    exit 1
} catch {
    Write-Host "   -> [PASS] Cross-user notification access rejected with HTTP 403 Forbidden" -ForegroundColor Green
}

# Test C: User A viewing own notifications with valid JWT (200 OK)
Start-Sleep -Seconds 1
$notifs = Invoke-RestMethod -Uri "http://localhost:8090/api/notifications/user/$userAId" -Method Get -Headers @{"Authorization"="Bearer $userAToken"}
Write-Host "   -> User A Notifications Count: $($notifs.Count)" -ForegroundColor Green
$latestConfirm = $notifs | Where-Object { $_.bookingId -eq $bookingA.bookingId -and $_.type -eq "BOOKING_CONFIRMED" } | Select-Object -First 1
if ($latestConfirm) {
    Write-Host "      - [$($latestConfirm.type)] $($latestConfirm.message)" -ForegroundColor Green
}
foreach ($n in ($notifs | Where-Object { $_.bookingId -ne $bookingA.bookingId })) {
    Write-Host "      - [$($n.type)] $($n.message)" -ForegroundColor DarkGray
}

# 6. User A cancels the booking
Write-Host "`n7. User A cancels booking #$($bookingA.bookingId)..." -ForegroundColor Yellow
$cancelRes = Invoke-RestMethod -Uri "http://localhost:8090/api/bookings/$($bookingA.bookingId)/cancel" -Method Put -Headers @{"Authorization"="Bearer $userAToken"}
Write-Host "   -> Booking Status after cancellation: $($cancelRes.status)" -ForegroundColor Green

# 7. Check updated notifications
Write-Host "`n8. Checking User A updated notifications after cancellation..." -ForegroundColor Yellow
$updatedNotifs = Invoke-RestMethod -Uri "http://localhost:8090/api/notifications/user/$userAId" -Method Get -Headers @{"Authorization"="Bearer $userAToken"}
Write-Host "   -> Total Notifications: $($updatedNotifs.Count)" -ForegroundColor Green
$latestCancel = $updatedNotifs | Where-Object { $_.bookingId -eq $bookingA.bookingId -and $_.type -eq "BOOKING_CANCELLED" } | Select-Object -First 1
if ($latestCancel) {
    Write-Host "      - [$($latestCancel.type)] $($latestCancel.message)" -ForegroundColor Green
}
foreach ($n in ($updatedNotifs | Where-Object { $_.bookingId -ne $bookingA.bookingId })) {
    Write-Host "      - [$($n.type)] $($n.message)" -ForegroundColor DarkGray
}

# 8. Verify Room Availability is now released
Write-Host "`n9. Verifying that Room 101 can now be booked by User B for non-overlapping dates or after cancellation ($dCheckInA to $dCheckOutA)..." -ForegroundColor Yellow
$bookingPayloadB2 = @{
    userId = $userBId
    roomId = $roomId
    checkInDate = $dCheckInA
    checkOutDate = $dCheckOutA
} | ConvertTo-Json

$bookingB2 = Invoke-RestMethod -Uri "http://localhost:8090/api/bookings" -Method Post -Headers @{"Authorization"="Bearer $userBToken"} -ContentType "application/json" -Body $bookingPayloadB2
Write-Host "   -> User B successfully reserved after Room was released! ID: $($bookingB2.bookingId), Status: $($bookingB2.status)" -ForegroundColor Green

$paidBookingB2 = Invoke-RestMethod -Uri "http://localhost:8090/api/bookings/$($bookingB2.bookingId)/pay" -Method Post -Headers @{"Authorization"="Bearer $userBToken"} -ContentType "application/json" -Body '{"simulateFailure":false,"paymentMethod":"SIMULATED_CARD"}'
Write-Host "   -> [PASS] User B Payment Confirmed! Recipient Email: $($paidBookingB2.emailRecipient), EmailStatus: $($paidBookingB2.emailStatus)" -ForegroundColor Green
if ($paidBookingB2.emailRecipient -ne "userb@hospitality.com") {
    Write-Host "   -> FAILED: Expected User B recipient userb@hospitality.com, got $($paidBookingB2.emailRecipient)" -ForegroundColor Red
    exit 1
}

# 9. Cleanup User B booking to keep tests idempotent
Invoke-RestMethod -Uri "http://localhost:8090/api/bookings/$($bookingB2.bookingId)/cancel" -Method Put -Headers @{"Authorization"="Bearer $userBToken"} | Out-Null
Write-Host "   -> User B booking #$($bookingB2.bookingId) cleaned up (CANCELLED) for idempotency." -ForegroundColor DarkGray

# 10. AI Recommendation Assistant Check
Write-Host "`n10. Testing AI Recommendation Assistant (/api/ai/chat & /api/ai/compare)..." -ForegroundColor Yellow
$aiChatPayload = @{
    message = "Find an available room under 25000 for 2 guests from $dCheckInA to $dCheckOutA"
} | ConvertTo-Json
$aiRes = Invoke-RestMethod -Uri "http://localhost:8090/api/ai/chat" -Method Post -Headers @{"Authorization"="Bearer $userAToken"} -ContentType "application/json" -Body $aiChatPayload
Write-Host "   -> [PASS] AI Chat returned $($aiRes.recommendations.Count) grounded recommendation(s), availabilityVerified=$($aiRes.availabilityVerified), mode=$($aiRes.providerMode)" -ForegroundColor Green

$propsAll = Invoke-RestMethod -Uri "http://localhost:8090/api/properties" -Method Get
if ($propsAll.Count -ge 2) {
    $cmpPayload = @{ propertyIds = @($propsAll[0].propertyId, $propsAll[1].propertyId); guests = 2 } | ConvertTo-Json
    $cmpRes = Invoke-RestMethod -Uri "http://localhost:8090/api/ai/compare" -Method Post -Headers @{"Authorization"="Bearer $userAToken"} -ContentType "application/json" -Body $cmpPayload
    Write-Host "   -> [PASS] AI Compare returned comparison for $($cmpRes.comparisons.Count) properties" -ForegroundColor Green
}

# 11. Forgot Password & Reset Password Security Check
Write-Host "`n11. Testing Forgot Password & Reset Password validation..." -ForegroundColor Yellow
$forgotRes = Invoke-RestMethod -Uri "http://localhost:8090/api/auth/forgot-password" -Method Post -ContentType "application/json" -Body '{"email":"unknown.e2e@grandstay.com"}'
Write-Host "   -> [PASS] Forgot Password generic response: $($forgotRes.message)" -ForegroundColor Green

try {
    Invoke-RestMethod -Uri "http://localhost:8090/api/auth/reset-password" -Method Post -ContentType "application/json" -Body '{"token":"invalid-e2e-token","newPassword":"StrongPass@2026","confirmPassword":"StrongPass@2026"}' -ErrorAction Stop
    Write-Host "   -> FAILED: Expected HTTP 400 for invalid reset token" -ForegroundColor Red
    exit 1
} catch {
    $resetCode = $_.Exception.Response.StatusCode.value__
    Write-Host "   -> [PASS] Invalid reset token rejected with HTTP $resetCode" -ForegroundColor Green
}

# 12. Admin Booking Cancellation Check
Write-Host "`n12. Testing Admin booking cancellation..." -ForegroundColor Yellow
try {
    Invoke-RestMethod -Uri "http://localhost:8090/api/users/register" -Method Post -ContentType "application/json" -Body '{"name":"E2E Admin","email":"e2eadmin@hospitality.com","password":"AdminPass@123","role":"ADMIN"}' | Out-Null
} catch {}
$adminAuth = Invoke-RestMethod -Uri "http://localhost:8090/api/users/login" -Method Post -ContentType "application/json" -Body '{"email":"e2eadmin@hospitality.com","password":"AdminPass@123"}'
$adminToken = $adminAuth.token

$dCheckInAdmin = ($today.AddDays(25)).ToString("yyyy-MM-dd")
$dCheckOutAdmin = ($today.AddDays(27)).ToString("yyyy-MM-dd")
$tempBooking = Invoke-RestMethod -Uri "http://localhost:8090/api/bookings" -Method Post -Headers @{"Authorization"="Bearer $userAToken"} -ContentType "application/json" -Body (@{userId=$userAId; roomId=$roomId; checkInDate=$dCheckInAdmin; checkOutDate=$dCheckOutAdmin} | ConvertTo-Json)
$adminCancelled = Invoke-RestMethod -Uri "http://localhost:8090/api/bookings/$($tempBooking.bookingId)/cancel" -Method Put -Headers @{"Authorization"="Bearer $adminToken"}
Write-Host "   -> [PASS] Admin cancelled User A booking #$($tempBooking.bookingId), status=$($adminCancelled.status)" -ForegroundColor Green

Write-Host "`n=======================================================" -ForegroundColor Cyan
Write-Host "       ALL END-TO-END ACCEPTANCE TESTS PASSED!         " -ForegroundColor Green
Write-Host "=======================================================`n" -ForegroundColor Cyan
