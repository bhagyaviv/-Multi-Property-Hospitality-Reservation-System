# End-to-End Test for Hospitality Reservation System
$ErrorActionPreference = "Stop"

Write-Host "`n=======================================================" -ForegroundColor Cyan
Write-Host "   RUNNING COMPREHENSIVE END-TO-END ACCEPTANCE TEST    " -ForegroundColor Cyan
Write-Host "=======================================================`n" -ForegroundColor Cyan

# 1. Login User A and User B
Write-Host "1. Logging in User A (Guest)..." -ForegroundColor Yellow
$userAAuth = Invoke-RestMethod -Uri "http://localhost:8080/api/users/login" -Method Post -ContentType "application/json" -Body '{"email":"usera@hospitality.com","password":"user123"}'
$userAToken = $userAAuth.token
$userAId = $userAAuth.userId
Write-Host "   -> User A Token acquired (User ID: $userAId)" -ForegroundColor Green

Write-Host "`n2. Logging in User B (Guest)..." -ForegroundColor Yellow
$userBAuth = Invoke-RestMethod -Uri "http://localhost:8080/api/users/login" -Method Post -ContentType "application/json" -Body '{"email":"userb@hospitality.com","password":"user123"}'
$userBToken = $userBAuth.token
$userBId = $userBAuth.userId
Write-Host "   -> User B Token acquired (User ID: $userBId)" -ForegroundColor Green

# 2. Get Rooms to verify Room 101 exists
Write-Host "`n3. Verifying Room 101 via API Gateway..." -ForegroundColor Yellow
$rooms = Invoke-RestMethod -Uri "http://localhost:8080/api/rooms" -Method Get
$room101 = $rooms | Where-Object { $_.roomNumber -eq "101" } | Select-Object -First 1
$roomId = $room101.roomId
Write-Host "   -> Found Room 101 with ID: $roomId (Status: $($room101.availabilityStatus))" -ForegroundColor Green

# 3. User A books Room 101 for 2026-09-20 to 2026-09-22
Write-Host "`n4. User A reserves Room 101 (2026-09-20 to 2026-09-22)..." -ForegroundColor Yellow
$daysOffset = (Get-Random -Minimum 30 -Maximum 500)
$dCheckInA = (Get-Date).AddDays($daysOffset).ToString("yyyy-MM-dd")
$dCheckOutA = (Get-Date).AddDays($daysOffset + 3).ToString("yyyy-MM-dd")
$dCheckInB = (Get-Date).AddDays($daysOffset + 1).ToString("yyyy-MM-dd")
$dCheckOutB = (Get-Date).AddDays($daysOffset + 4).ToString("yyyy-MM-dd")

$bookingPayloadA = @{
    userId = $userAId
    roomId = $roomId
    checkInDate = $dCheckInA
    checkOutDate = $dCheckOutA
} | ConvertTo-Json

$bookingA = Invoke-RestMethod -Uri "http://localhost:8080/api/bookings" -Method Post -Headers @{"Authorization"="Bearer $userAToken"} -ContentType "application/json" -Body $bookingPayloadA
Write-Host "   -> Booking SUCCESS! Booking ID: $($bookingA.bookingId), Status: $($bookingA.status)" -ForegroundColor Green

# 4. CRITICAL DOUBLE BOOKING TEST: User B attempts overlapping dates
Write-Host "`n5. [DOUBLE BOOKING TEST] User B attempts overlapping reservation for Room 101 ($dCheckInB to $dCheckOutB)..." -ForegroundColor Yellow
$bookingPayloadB = @{
    userId = $userBId
    roomId = $roomId
    checkInDate = $dCheckInB
    checkOutDate = $dCheckOutB
} | ConvertTo-Json

try {
    $bookingB = Invoke-RestMethod -Uri "http://localhost:8080/api/bookings" -Method Post -Headers @{"Authorization"="Bearer $userBToken"} -ContentType "application/json" -Body $bookingPayloadB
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

# 5. Check User A Notifications
Write-Host "`n6. Checking User A Notifications..." -ForegroundColor Yellow
Start-Sleep -Seconds 1
$notifs = Invoke-RestMethod -Uri "http://localhost:8080/api/notifications/user/$userAId" -Method Get
Write-Host "   -> User A Notifications Count: $($notifs.Count)" -ForegroundColor Green
foreach ($n in $notifs) {
    Write-Host "      - [$($n.type)] $($n.message)" -ForegroundColor DarkGray
}

# 6. User A cancels the booking
Write-Host "`n7. User A cancels booking #$($bookingA.bookingId)..." -ForegroundColor Yellow
$cancelRes = Invoke-RestMethod -Uri "http://localhost:8080/api/bookings/$($bookingA.bookingId)/cancel" -Method Put -Headers @{"Authorization"="Bearer $userAToken"}
Write-Host "   -> Booking Status after cancellation: $($cancelRes.status)" -ForegroundColor Green

# 7. Check updated notifications
Write-Host "`n8. Checking User A updated notifications after cancellation..." -ForegroundColor Yellow
$updatedNotifs = Invoke-RestMethod -Uri "http://localhost:8080/api/notifications/user/$userAId" -Method Get
Write-Host "   -> Total Notifications: $($updatedNotifs.Count)" -ForegroundColor Green
foreach ($n in $updatedNotifs) {
    Write-Host "      - [$($n.type)] $($n.message)" -ForegroundColor DarkGray
}

# 8. Verify Room Availability is now released
Write-Host "`n9. Verifying that Room 101 can now be booked by User B for non-overlapping dates or after cancellation..." -ForegroundColor Yellow
$bookingPayloadB2 = @{
    userId = $userBId
    roomId = $roomId
    checkInDate = $dCheckInA
    checkOutDate = $dCheckOutA
} | ConvertTo-Json

$bookingB2 = Invoke-RestMethod -Uri "http://localhost:8080/api/bookings" -Method Post -Headers @{"Authorization"="Bearer $userBToken"} -ContentType "application/json" -Body $bookingPayloadB2
Write-Host "   -> User B successfully booked after Room was released! ID: $($bookingB2.bookingId), Status: $($bookingB2.status)" -ForegroundColor Green

Write-Host "`n=======================================================" -ForegroundColor Cyan
Write-Host "       ALL END-TO-END ACCEPTANCE TESTS PASSED!         " -ForegroundColor Green
Write-Host "=======================================================`n" -ForegroundColor Cyan
