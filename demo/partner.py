#!/usr/bin/env python3
"""Sample answers for the Partner app's screens, a shop and a driver. Run: python3 demo/partner.py"""
import json
from datetime import datetime, timedelta, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
NOW = datetime(2026, 12, 31, 14, 0, tzinfo=timezone.utc)
ago = lambda minutes: (NOW - timedelta(minutes=minutes)).isoformat()
page = {'links': {}, 'meta': {'current_page': 1, 'last_page': 1, 'per_page': 15, 'total': 3}}
choice = lambda value, label: {'value': value, 'label': label}
user = lambda role, name: {'id': 9 if role == 'vendor' else 12, 'full_name': name, 'email': f'{role}@example.com', 'is_email_verified': True, 'phone_number': '03001234567', 'avatar_url': None, 'role': role, 'is_active': True, 'created_at': ago(90000)}


def item(n, title, quantity, total, size=None, note=None):
    return {'id': n, 'title': title, 'image_url': None, 'size_name': size, 'quantity': quantity, 'unit_price': total, 'total_price': total, 'note': note, 'toppings': [], 'drinks': [], 'left_out': []}


def order(number, status, label, kind=('delivery', 'Home delivery'), who='Ayesha Khan', total='1579.00', minutes=12, **more):
    return {'order_number': number, 'status': choice(status, label), 'delivery_type': choice(*kind), 'needs_driver': status == 'ready' and kind[0] == 'delivery', 'is_self_delivery': False, 'is_driver_late': False,
            'customer_name': who, 'customer_phone': '03001234567', 'item_count': 3, 'item_summary': '2 × Beef Biryani, 1 × Cola', 'total_price': total, 'created_at': ago(minutes), **more}


detail = {'delivery_address': 'House 42, Street 18, G-9/3, Islamabad', 'additional_info': 'Ring the bell twice', 'subtotal': '1750.00', 'offer_discount': '246.00', 'promo_discount': '0.00', 'delivery_cost': '150.00',
          'income_tax': '75.00', 'service_charge': '0.00', 'items': [item(1, 'Beef Biryani', 2, '1394.00', 'Full', 'Extra spicy please'), item(2, 'Cola 345 ml', 1, '110.00')]}
split = {'is_final': False, 'shop': {'food': '1504.00', 'offer': '246.00', 'tax': '75.00', 'commission': '150.40', 'commission_percent': '10', 'delivery': '0.00', 'delivery_share': '0.00', 'keeps': '1428.60'}}
series = [0, 0, 0, 0, 0, 0, 0, 0, 0, 320, 890, 1500, 2850, 3600, 2100, 1250, 900, 1800, 3900, 5200, 4100, 1900, 0, 0]


def product(n, title, category, price, active=True, sizes=0):
    return {'id': n, 'title': title, 'description': None, 'image_url': None, 'base_price': price, 'preparation_time_mins': 20, 'is_free_delivery': False, 'is_active': active, 'is_archived': False, 'vendor_category_id': None,
            'category': {'id': 1, 'name': category}, 'sizes_count': sizes, 'sizes': [], 'ingredient_ids': [], 'toppings': [], 'drink_ids': []}


def job(status, label, number='DS-10482', missing=None):
    maps = 'https://www.google.com/maps/dir/?api=1&destination=33.69,73.03'
    return {'id': 71 if number == 'DS-10482' else 72, 'order_number': number, 'status': choice(status, label), 'item_count': 3, 'total_price': '1579.00', 'payment_method': 'Cash', 'note': 'Ring the bell twice',
            'shop': {'name': 'Biryani Darbar', 'phone_number': '0512345678', 'address': 'F-10 Markaz, Islamabad', 'latitude': 33.69, 'longitude': 73.01, 'directions_url': maps},
            'customer': {'name': 'Ayesha Khan', 'phone': '03001234567', 'address': 'House 42, Street 18, G-9/3, Islamabad', 'latitude': 33.688, 'longitude': 73.03, 'directions_url': maps},
            'created_at': ago(30), 'delivered_at': ago(5) if status == 'delivered' else None, 'missing_balance': missing}


extra = lambda n, name, **more: {'id': n, 'name': name, 'is_global': True, 'is_active': True, 'image_url': None, **more}
offer = {'id': 1, 'type': 'offer', 'title': 'Hot & Crispy Offer', 'subtitle': 'Get up to 20% off', 'style': 'color', 'picture_fit': 'fill', 'color_from': None, 'color_to': None, 'gradient_angle': 135, 'text_color': 'light', 'text_align': 'left', 'shade_strength': 'medium', 'shade_color': None,
         'image_url': None, 'discount_percent': '20.00', 'target_type': 'product', 'target_id': 17, 'target_url': None, 'sort_order': 0, 'valid_from': '2027-01-01T09:00', 'valid_to': '2027-01-07T23:59', 'has_ended': False, 'is_active': True}
settings = {
    'shop': {'shop_name': 'Biryani Darbar', 'slug': 'biryani-darbar-8', 'logo_url': None, 'cover_url': None, 'phone_number': '051 2345678', 'address': 'Shop 4, F-10 Markaz, Islamabad', 'latitude': '33.6900', 'longitude': '73.0100',
             'opening_hours': [{'day': d, 'is_open': d != 'monday', 'opens': '11:00', 'closes': '01:00' if d in ('friday', 'saturday') else '23:30'} for d in ('monday', 'tuesday', 'wednesday', 'thursday', 'friday', 'saturday', 'sunday')]},
    'delivery': {'choices': [{'value': 'system', 'label': 'Platform drivers', 'is_chosen': False, 'is_allowed': True, 'is_locked': False, 'hint': None}, {'value': 'own', 'label': 'My own drivers', 'is_chosen': False, 'is_allowed': True, 'is_locked': False, 'hint': None}, {'value': 'self', 'label': 'I deliver myself', 'is_chosen': True, 'is_allowed': True, 'is_locked': False, 'hint': None}],
                 'order_types': [{'value': 'delivery', 'is_on': True, 'is_allowed': True}, {'value': 'pickup', 'is_on': True, 'is_allowed': True}, {'value': 'dine_in', 'is_on': False, 'is_allowed': False}], 'takes_orders': True, 'is_over_limit': False, 'radius_km': '8', 'default_radius_km': 10,
                 'charge': {'type': 'distance', 'may_use_own': True, 'amounts': {'delivery_flat_charge': None, 'delivery_base_km': '3.0', 'delivery_base_charge': '100.00', 'delivery_per_km_charge': '30.00'}, 'platform': {'type': 'flat', 'flat_charge': 150, 'base_km': 0, 'base_charge': 0, 'per_km_charge': 0}},
                 'has_pin': True, 'missing_drivers': None, 'can_self_deliver': True},
}
own = {'is_allowed': True, 'is_using_own_drivers': False, 'drivers': [
    {'id': 12, 'name': 'Hassaan Awan', 'email': 'h@example.com', 'phone_number': '03211234567', 'vehicle': 'Bike · RIZ-1234', 'status': 'approved', 'rejection_reason': None, 'is_active': True, 'is_online': True, 'cash': '3150.00'},
    {'id': 13, 'name': 'Usman Tariq', 'email': 'u@example.com', 'phone_number': '03331234567', 'vehicle': 'Bike · LEB-77', 'status': 'pending', 'rejection_reason': None, 'is_active': True, 'is_online': False, 'cash': '0.00'}]}
statement = {'id': 5, 'shop_id': 9, 'shop_name': 'Biryani Darbar', 'from': '2026-12-22', 'date': '2026-12-28', 'opens_at': '2026-12-21T19:00:00Z', 'closes_at': '2026-12-28T19:00:00Z', 'due_at': '2027-01-03T19:00:00Z', 'is_overdue': False,
             'opening_balance': '-300.00', 'closing_balance': '-1450.00', 'remaining': '-1450.00', 'status': 'open', 'status_label': 'Not paid', 'settled_at': None}
entries = [{'id': 8, 'label': 'Commission', 'amount': '-150.40', 'balance_after': '-1450.00', 'order_number': 'DS-10391', 'note': None, 'created_at': ago(300)}, {'id': 7, 'label': 'Payment received', 'amount': '900.00', 'balance_after': '-1299.60', 'order_number': None, 'note': None, 'created_at': ago(2000)}]
payments = {'dues': {'kind': 'commission', 'state': 'due', 'is_locked': False, 'amount': '1450.00', 'pay_by': '2027-01-03T19:00:00Z', 'has_waiting': False}, 'plan': None, 'statement': statement, 'unfinished_orders': [],
            'accounts': [{'id': 1, 'type': 'easypaisa', 'type_label': 'Easypaisa', 'account_name': 'BackCAPS', 'account_number': '0300 0000000', 'bank_name': None, 'note': None, 'is_active': True}, {'id': 2, 'type': 'bank', 'type_label': 'Bank', 'account_name': 'BackCAPS Pvt Ltd', 'account_number': 'PK00 TEST 0000 0000', 'bank_name': 'Test Bank', 'note': 'Write your shop name', 'is_active': True}],
            'data': [{'id': 3, 'purpose': 'commission', 'purpose_label': 'Commission', 'amount': '900.00', 'paid_to': 'Easypaisa', 'transaction_number': 'T-88', 'has_receipt': True, 'is_pdf': False, 'status': 'approved', 'status_label': 'Approved', 'note': None, 'created_at': ago(9000)},
                     {'id': 2, 'purpose': 'commission', 'purpose_label': 'Commission', 'amount': '900.00', 'paid_to': 'Easypaisa', 'transaction_number': None, 'has_receipt': True, 'is_pdf': False, 'status': 'rejected', 'status_label': 'Rejected', 'note': 'The picture is too blurry to read.', 'created_at': ago(10000)}], **page}
review = lambda n, who, stars, text, reply=None: {'id': n, 'customer_name': who, 'order_number': f'DS-10{n}', 'shop_name': 'Biryani Darbar', 'is_hidden': False, 'rating': stars, 'comment': text, 'reply': reply, 'created_at': ago(n * 60)}
shared = {
    'GET app-config': {'timezone': 'Asia/Karachi', 'currency': 'PKR', 'color_scheme': 'blue', 'live': None, 'push': None},
    'GET unread-counts': {'notifications': 2, 'chats': 1}, 'GET notifications': {'data': [{'id': 3, 'title': 'New order DS-10490', 'body': 'Rs. 1,240, home delivery.', 'type': 'order', 'order_number': 'DS-10490', 'is_read': False, 'created_at': ago(2)}]},
    'GET chats': {'data': [{'id': 31, 'kind': 'customer', 'title': 'Ayesha Khan', 'unread': 1, 'order_number': 'DS-10482', 'last_message': 'Please make it extra spicy.', 'last_message_at': ago(4)}]}, 'POST auth/logout': {},
    'GET application': {'status': 'pending', 'reason': None},
}
shop = {
    **shared, 'GET auth/me': {'user': user('vendor', 'Bilal Ahmed'), 'is_approved': True, 'needs_email_verification': False, 'permissions': []},
    'GET vendor': {'shop': {'name': 'Biryani Darbar', 'slug': 'biryani-darbar-8', 'logo_url': None, 'is_open': True, 'has_location': True, 'has_hours': True, 'order_types': ['delivery', 'pickup'], 'missing_drivers': None, 'can_self_deliver': True},
                   'dues': {'kind': 'commission', 'state': 'due', 'is_locked': False, 'amount': '1450.00', 'pay_by': ago(-4000), 'has_waiting': False}, 'standing': {'balance': '-1450.00', 'owes': '1450.00', 'limit': '10000.00', 'is_near_limit': False, 'is_over_limit': False},
                   'menu': {'products': 24, 'active_products': 21, 'offers': 2, 'active_offers': 1}, 'order_counts': {'pending': 1, 'accepted': 4, 'ready': 2}, 'new_orders': [{'id': 90, 'order_number': 'DS-10490', 'type': 'Home delivery', 'total_price': '1240.00'}]},
    'GET vendor/report': {'period': {'value': 'today', 'label': 'Today', 'previous_label': 'Yesterday', 'from': '2026-12-31', 'to': '2026-12-31', 'today': '2026-12-31'}, 'periods': [choice('today', 'Today'), choice('week', 'This week'), choice('month', 'This month'), choice('year', 'This year')],
                          'totals': {'sales': 30310, 'orders': 24, 'average': 1262.9, 'customers': 19}, 'previous': {'sales': 27640, 'orders': 21, 'average': 1316.2, 'customers': 18},
                          'series': [{'label': f'{h}:00', 'short_label': f'{h % 12 or 12}{"am" if h < 12 else "pm"}', 'sales': s, 'orders': s // 900, 'previous_sales': 0} for h, s in enumerate(series)], 'statuses': {'new': 1, 'in_progress': 6, 'completed': 24, 'cancelled': 1}, 'types': [],
                          'best_sellers': [{'name': 'Beef Biryani', 'count': 31, 'sales': 18600}, {'name': 'Chicken Karahi', 'count': 12, 'sales': 9400}], 'top_customers': []},
    'GET vendor/orders': {'counts': {'pending': 1, 'accepted': 4, 'ready': 2}, 'data': [order('DS-10490', 'placed', 'New', total='1240.00', minutes=2), order('DS-10488', 'placed', 'New', ('dine_in', 'Dine-in'), 'Hamza Ali', '2350.00', 6), order('DS-10482', 'ready', 'Ready', who='Sara Malik') | {'is_driver_late': True}], **page},
    'GET vendor/orders/*': {'order': order('DS-10490', 'placed', 'New', **detail), 'actions': ['accept', 'reject'], 'drivers': [], 'split': split, 'chats': [{'id': 31, 'title': 'Ayesha Khan', 'kind': 'customer', 'unread': 1}]},
    'PUT vendor/orders/*': {'order': order('DS-10490', 'accepted', 'Accepted', **detail), 'actions': ['prepare', 'reject'], 'drivers': [], 'split': split, 'chats': []},
    'GET vendor/products': {'data': [product(17, 'Beef Biryani', 'Biryani & Rice', '350.00', sizes=2), product(18, 'Chicken Karahi', 'Karahi', '980.00'), product(19, 'Seekh Kebab', 'BBQ', '420.00', False)], **page},
    'GET vendor/product-choices': {'categories': [{'id': 1, 'name': 'Biryani & Rice'}, {'id': 2, 'name': 'BBQ'}, {'id': 3, 'name': 'Karahi'}, {'id': 4, 'name': 'Burgers'}], 'vendor_categories': [{'id': 1, 'name': 'Family deals'}],
                                   'sizes': [extra(1, 'Half'), extra(2, 'Full'), extra(3, 'Family')], 'toppings': [extra(5, 'Raita', default_price='50.00'), extra(6, 'Boiled Egg', default_price='40.00')],
                                   'ingredients': [extra(8, 'Onion'), extra(9, 'Mint'), extra(10, 'Potato')], 'drinks': [extra(3, 'Cola', price='110.00', volume='345 ml'), extra(4, 'Water', price='80.00', volume='1.5 L')]},
    'GET vendor/products/*': {'product': product(17, 'Beef Biryani', 'Biryani & Rice', '350.00', sizes=2) | {'description': 'Slow-cooked beef with long rice.', 'sizes': [{'id': 1, 'name': 'Half', 'price': '350.00'}, {'id': 2, 'name': 'Full', 'price': '600.00'}],
                              'toppings': [{'id': 5, 'name': 'Raita', 'price': '50.00'}, {'id': 77, 'name': 'Old sauce', 'price': '20.00'}], 'ingredient_ids': [8, 9], 'drink_ids': [3]}},
    'GET vendor/drivers': own, 'POST vendor/drivers': own, 'PUT vendor/drivers/*': own, 'POST vendor/drivers/*': own,
    'GET vendor/payments': payments, 'POST vendor/payments': {**payments, 'dues': {**payments['dues'], 'has_waiting': True}},
    'GET vendor/wallet': {'standing': {'balance': '-1450.00', 'owes': '1450.00', 'limit': '10000.00', 'is_near_limit': False, 'is_over_limit': False}, 'takes_commission': True, 'commission_percent': 10, 'delivery_share_percent': 0, 'data': entries, **page},
    'GET vendor/statements': {'is_on': True, 'data': [statement, {**statement, 'id': 4, 'from': '2026-12-15', 'date': '2026-12-21', 'due_at': None, 'closing_balance': '620.00', 'remaining': '0.00', 'status': 'settled', 'status_label': 'Settled'}], **page},
    'GET vendor/statements/*': {'statement': statement, 'lines': [{'label': 'Commission on 24 orders', 'amount': '-3031.00'}, {'label': 'Cash a platform driver took', 'amount': '1881.00'}], 'data': entries, **page},
    'GET vendor/offers': {'data': [offer, {**offer, 'id': 2, 'type': 'promotion', 'title': 'Family deals are here', 'subtitle': 'Big plates for the whole table', 'discount_percent': None, 'color_from': '#fde047', 'color_to': '#fb923c', 'text_color': 'dark', 'text_align': 'right', 'valid_from': None, 'valid_to': None, 'is_active': False}], **page},
    'GET vendor/offer-targets': {'products': [{'id': 17, 'name': 'Beef Biryani'}, {'id': 18, 'name': 'Chicken Karahi'}, {'id': 19, 'name': 'Seekh Kebab'}], 'categories': [{'id': 1, 'name': 'Biryani & Rice'}, {'id': 2, 'name': 'BBQ'}]},
    'POST vendor/offers': {'offer': offer}, 'POST vendor/offers/*': {'offer': offer}, 'DELETE vendor/offers/*': {},
    'GET vendor/extras/sizes': {'data': [extra(1, 'Half', is_global=False), extra(2, 'Full')], **page}, 'GET vendor/extras/ingredients': {'data': [extra(8, 'Onion')], **page}, 'GET vendor/extras/toppings': {'data': [extra(5, 'Raita', default_price='50.00')], **page},
    'GET vendor/extras/drinks': {'data': [extra(3, 'Cola', price='110.00', volume='345 ml', drink_type='Soft drink', is_global=False), extra(4, 'Water', price='80.00', volume='1.5 L', is_global=False, is_active=False)], **page}, 'POST vendor/extras/*': {'item': extra(30, 'New one', is_global=False)},
    'GET vendor/shop': settings, 'POST vendor/shop': settings, 'PUT vendor/shop/*': settings,
    'POST vendor/products': {'product': product(20, 'New dish', 'BBQ', '500.00')}, 'POST vendor/products/*': {'product': product(17, 'Beef Biryani', 'Biryani & Rice', '350.00')}, 'DELETE vendor/products/*': {'product': product(17, 'Beef Biryani', 'Biryani & Rice', '350.00')},
    'PUT vendor/products/*': {'product': product(19, 'Seekh Kebab', 'BBQ', '420.00')},
    'GET vendor/reviews': {'rating': {'average': '4.6', 'count': 212, 'stars': {'5': 150, '4': 40, '3': 12, '2': 4, '1': 6}}, 'data': [review(4, 'Ayesha Khan', 5, 'The best biryani in Islamabad.', 'Thank you so much!'), review(9, 'Hamza Ali', 2, 'It came cold.')], **page},
}
driver = {
    **shared, 'GET auth/me': {'user': user('driver', 'Hassaan Awan'), 'is_approved': True, 'needs_email_verification': False, 'permissions': []},
    'GET driver': {'is_online': True, 'is_system_driver': True, 'current_job': None, 'offers': [job('ready', 'Ready'), job('ready', 'Ready', 'DS-10483', 350.5)]}, 'PUT driver/online': {'is_online': True},
    'GET driver/jobs': {'data': [job('delivered', 'Delivered', 'DS-10391')], **page}, 'GET driver/jobs/*': {'job': job('picked_up', 'On the way'), 'shares_location': True, 'chats': [{'id': 31, 'title': 'Ayesha Khan', 'kind': 'driver', 'unread': 0}]},
    'POST driver/jobs/*': {'job': job('ready', 'Ready'), 'shares_location': False, 'chats': []}, 'PUT driver/jobs/*': {'job': job('delivered', 'Delivered'), 'shares_location': False, 'chats': []},
    'GET driver/wallet': {'standing': {'balance': '4200.00', 'held': '1579.00', 'available': '2621.00'}, 'is_system_driver': True, 'needs_balance': True, 'data': [
        {'id': 2, 'label': 'Delivery earning', 'amount': '120.00', 'balance_after': '4200.00', 'order_number': 'DS-10391', 'note': None, 'created_at': ago(5)}, {'id': 1, 'label': 'Cash collected', 'amount': '-1579.00', 'balance_after': '4080.00', 'order_number': 'DS-10391', 'note': None, 'created_at': ago(5)}], **page},
}
text = json.dumps({'shop': shop, 'driver': driver}, ensure_ascii=False, separators=(',', ':'))
(ROOT / 'android/app/src/test/resources/partner.json').write_text(text)
(ROOT / 'DelicaciaSphere/Partner/PartnerAnswers.swift').write_text(f'// Written by demo/partner.py.\n#if DEBUG\nlet partnerAnswers = #"""\n{text}\n"""#\n#endif\n')
print(len(shop) + len(driver), 'answers')
