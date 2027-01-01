#!/usr/bin/env python3
"""Writes the answers of the offline demo for both apps: python3 demo/build.py
Menus come from staging (public pages only); the customer, orders and chats are made up."""
import json
import urllib.request
from datetime import datetime, timedelta, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
API = 'https://staging-food.backcaps.com/api/v1/'
NOW = datetime(2026, 12, 30, 19, 30, tzinfo=timezone(timedelta(hours=5)))


def get(path):
    request = urllib.request.Request(API + path, headers={'Accept': 'application/json', 'User-Agent': 'demo-builder'})
    return json.load(urllib.request.urlopen(request, timeout=20))


def ago(minutes):
    return (NOW - timedelta(minutes=minutes)).isoformat()


home, biryani, pizza = get('home'), get('shops/biryani-darbar-8'), get('shops/slice-street-pizza-9')
near = {2: 4.2, 8: 1.8, 9: 2.4, 10: 6.1, 15: 3.3}
for i, shop in enumerate(home['shops']):
    shop.update(distance_km=near.get(shop['id'], round(2.1 + i * 0.7, 1)), rating=[None, '4.7', '4.4', '4.9', '4.1'][i % 5], review_count=[0, 212, 58, 140, 9][i % 5])
home['shops'][3].update(is_open=False)
home['shops'][4].update(is_too_far=True)
home['offers'] = [{'id': 1, 'type': 'shop', 'title': 'Hot & Crispy Offer', 'subtitle': 'Up to 20% off your first order', 'banner_image_url': None, 'discount_percent': '20.00', 'href': '/shops/slice-street-pizza-9', 'is_external': False, 'dish_id': None,
                   'style': 'color', 'picture_fit': 'fill', 'color_from': None, 'color_to': None, 'gradient_angle': 135, 'text_color': 'light', 'text_align': 'left', 'shade_strength': 'medium', 'shade_color': None}]
home['offers'].append({**home['offers'][0], 'id': 2, 'type': 'promotion', 'title': 'Family deals are here', 'subtitle': 'Big plates for the whole table', 'discount_percent': None, 'color_from': '#fde047', 'color_to': '#fb923c', 'text_color': 'dark', 'text_align': 'right'})
home['favorite_ids'] = [home['dishes'][1]['id']]
home['dishes'] = home['dishes'][:10]
reviews = [
    {'id': 1, 'customer_name': 'Hamza', 'rating': 5, 'comment': 'Hot, fresh and right on time. The raita is the best in G-9.', 'reply': 'Thank you, Hamza! See you soon.', 'replied_at': ago(900), 'created_at': ago(1500)},
    {'id': 2, 'customer_name': 'Sana', 'rating': 4, 'comment': 'Great taste. I would like a little more spice.', 'reply': None, 'replied_at': None, 'created_at': ago(5200)},
    {'id': 3, 'customer_name': 'Bilal', 'rating': 5, 'comment': None, 'reply': None, 'replied_at': None, 'created_at': ago(9000)}]
rating = {'average': '4.7', 'count': 212, 'stars': {'5': 160, '4': 34, '3': 10, '2': 3, '1': 5}}
biryani.update(rating=rating, reviews=reviews)
biryani['shop'].update(distance_km=1.8, phone_number='0511234567')
biryani['sections'][0]['products'][0]['offer_percent'] = '15.00'
page = {'links': {'first': None, 'last': None, 'prev': None, 'next': None}, 'meta': {'current_page': 1, 'last_page': 1, 'per_page': 20, 'total': 3}}

dishes = [p for s in biryani['sections'] for p in s['products']]
cola = biryani['drinks'][0]
base = {'left_out': [], 'drinks': [], 'toppings': [], 'note': None, 'is_available': True, 'problem': None, 'offer': None, 'product_id': None, 'drink_id': None, 'size_name': None}
bucket = {
    'shop': {'id': 8, 'name': 'Biryani Darbar', 'slug': 'biryani-darbar-8', 'is_open': True, 'distance_km': 1.8, 'is_too_far': False}, 'delivery_type': 'delivery', 'order_types': ['delivery', 'pickup', 'dine_in'],
    'lines': [
        {**base, 'id': 1, 'kind': 'product', 'title': dishes[0]['title'], 'image_url': dishes[0]['image_url'], 'size_name': 'Full', 'quantity': 2, 'unit_price': '760.00', 'toppings': dishes[0]['toppings'][:1], 'left_out': dishes[0]['ingredients'][3:4], 'note': 'Extra spicy please', 'total': '1394.00', 'offer': {'title': 'Winter offer', 'percent': '15.00', 'amount': '246.00'}},
        {**base, 'id': 2, 'kind': 'drink', 'title': f"{cola['name']} {cola['volume']}", 'image_url': cola['image_url'], 'quantity': 1, 'unit_price': cola['price'], 'total': cola['price']}],
    'promo': {'code': 'WELCOME10', 'problem': None}, 'subtotal': '1750.00', 'offer_discount': '246.00', 'discount': '150.00', 'delivery_cost': '150.00', 'is_free_delivery': False, 'is_delivery_estimate': False,
    'income_tax': '75.00', 'service_charge': '0.00', 'total': '1579.00', 'min_order_amount': '300.00', 'problems': [], 'can_checkout': True, 'item_count': 3}
user = {'id': 12, 'full_name': 'Ayesha Khan', 'email': 'ayesha@example.com', 'is_email_verified': True, 'phone_number': '03001234567', 'avatar_url': None, 'role': 'customer', 'is_active': True, 'created_at': ago(90000)}
addresses = [
    {'id': 1, 'label': 'Home', 'address_details': 'Street 18, G-9/3, Islamabad', 'house_apartment_no': 'House 42', 'street': 'Street 18', 'postal_code': '44000', 'latitude': 33.6902, 'longitude': 73.0301, 'is_default': True},
    {'id': 2, 'label': 'Work', 'address_details': 'Jinnah Avenue, Blue Area, Islamabad', 'house_apartment_no': 'Floor 4, 62-W', 'street': None, 'postal_code': None, 'latitude': 33.7107, 'longitude': 73.0573, 'is_default': False}]


def order(number, status, label, minutes, total, summary, shop='Biryani Darbar', kind=('delivery', 'Home delivery')):
    return {'order_number': number, 'status': {'value': status, 'label': label}, 'delivery_type': {'value': kind[0], 'label': kind[1]}, 'payment_method': 'cash', 'customer_name': 'Ayesha Khan', 'customer_phone': '03001234567',
            'needs_driver': True, 'is_self_delivery': False, 'is_guest': False, 'shop': {'name': shop, 'slug': 'biryani-darbar-8', 'phone_number': '0511234567', 'address': 'G-9 Markaz, Islamabad'}, 'item_count': 3, 'item_summary': summary, 'total_price': total, 'created_at': ago(minutes)}


orders = [order('DS-10482', 'picked_up', 'On the way', 34, '1579.00', '2x Beef Biryani, 1x Cola'), order('DS-10479', 'preparing', 'Preparing', 12, '1990.00', '1x Beef Pepperoni Pizza', 'Slice Street Pizza', ('pickup', 'Pickup from the shop')),
          order('DS-10391', 'delivered', 'Delivered', 4200, '960.00', '1x Chicken Biryani, 2x Mineral Water'), order('DS-10277', 'cancelled', 'Cancelled', 9400, '640.00', '1x Chickpea Bowl', 'The Green Bowl')]
bill = {'delivery_address': 'House 42, Street 18, G-9/3, Islamabad', 'delivery_latitude': 33.6902, 'delivery_longitude': 73.0301, 'delivery_distance_km': 1.8, 'table_number': None, 'cancel_reason': None, 'additional_info': 'Ring the bell twice', 'delivered_at': None, 'is_paid': False,
        'subtotal': '1750.00', 'offer_discount': '246.00', 'promo_discount': '150.00', 'delivery_cost': '150.00', 'income_tax': '75.00', 'service_charge': '0.00', 'review': None,
        'items': [{'id': 1, 'title': dishes[0]['title'], 'image_url': dishes[0]['image_url'], 'size_name': 'Full', 'quantity': 2, 'unit_price': '760.00', 'total_price': '1394.00', 'offer_discount': '246.00', 'offer_title': 'Winter offer', 'note': 'Extra spicy please', 'toppings': [{'name': 'Boiled Egg', 'price': '60.00'}], 'drinks': [], 'left_out': ['Mint']},
                  {'id': 2, 'title': 'Cola 345 ml', 'image_url': None, 'size_name': None, 'quantity': 1, 'unit_price': '110.00', 'total_price': '110.00', 'offer_discount': '0.00', 'offer_title': None, 'note': None, 'toppings': [], 'drinks': [], 'left_out': []}]}
steps = [(1, 'placed', 'Placed', None, 34), (2, 'accepted', 'Accepted', None, 31), (3, 'preparing', 'Preparing', None, 28), (4, 'picked_up', 'On the way', 'Hassaan has your order and is on the way.', 6)]
timeline = [{'id': i, 'status': s, 'label': l, 'note': n, 'by': None, 'at': ago(m)} for i, s, l, n, m in steps]
running = {**orders[0], **bill, 'estimated_delivery_mins': 10, 'driver': {'id': 5, 'name': 'Hassaan Awan', 'phone': '03211234567'}, 'timeline': timeline}
done = {**orders[2], **bill, 'total_price': '1579.00', 'estimated_delivery_mins': None, 'driver': None, 'timeline': timeline}
chats = [{'id': 31, 'kind': 'driver', 'title': 'Hassaan Awan', 'unread': 2, 'can_write': True, 'notice': None}, {'id': 30, 'kind': 'shop', 'title': 'Biryani Darbar', 'unread': 0, 'can_write': True, 'notice': None}]
message = lambda i, text, mine, m: {'id': i, 'text': text, 'is_mine': mine, 'from': 'Ayesha' if mine else 'Hassaan', 'side': 'owner', 'sent_at': ago(m)}

answers = {
    'GET app-config': {'timezone': 'Asia/Karachi', 'currency': 'PKR', 'color_scheme': 'blue', 'live': None, 'push': {'is_on': False, 'android_channel': 'orders'}},
    'POST guest': {'guest_token': 'demo'},
    'GET auth/me': {'user': user, 'is_approved': True, 'needs_email_verification': False, 'permissions': []},
    'POST auth/login': {'token': 'demo', 'user': user}, 'POST auth/register': {'token': 'demo', 'user': user},
    'GET home': home, 'GET shops': {'data': home['shops'], **page}, 'GET categories/*/shops': {'data': [{**s, 'from_price': '320.00'} for s in home['shops'][:4]], **page},
    'GET shops/slice-street-pizza-9': pizza, 'GET shops/*/reviews': {'data': reviews, 'rating': rating, **page}, 'GET shops/*': biryani,
    'GET search': {'shops': home['shops'][1:2], 'dishes': home['dishes'][:4], 'favorite_ids': []}, 'GET search/live': {'shops': home['shops'][1:2], 'dishes': home['dishes'][:4], 'favorite_ids': []},
    'GET search/recent': {'data': ['zinger', 'beef biryani', 'pizza']},
    'GET bucket': {'bucket': bucket}, 'POST bucket/*': {'bucket': bucket}, 'PUT bucket/*': {'bucket': bucket}, 'DELETE bucket/*': {'bucket': bucket},
    'GET checkout': {'bucket': bucket, 'addresses': addresses, 'customer': {'name': 'Ayesha Khan', 'phone': '03001234567'}, 'shop_area': {'latitude': 33.6887, 'longitude': 73.0322, 'radius_km': 8}, 'needs_pin': True},
    'POST checkout': {'order': running}, 'GET addresses': {'data': addresses}, 'POST addresses': {'address': addresses[0]}, 'PUT addresses/*': {'address': addresses[0]},
    'POST maps/address': {'address': 'Street 18, G-9/3, Islamabad'}, 'GET favorites': {'data': home['dishes'][1:4]},
    'GET orders': {'data': orders, **page}, 'GET orders/DS-10391': {'order': done, 'can_cancel': False, 'can_review': True, 'chats': [], 'tracking': None},
    'GET orders/*': {'order': running, 'can_cancel': False, 'can_review': False, 'chats': chats, 'tracking': {'driver': {'latitude': 33.6893, 'longitude': 73.0338, 'updated_at': ago(0)}, 'shop': {'latitude': 33.6887, 'longitude': 73.0322}, 'destination': {'latitude': 33.6902, 'longitude': 73.0301}}},
    'PUT orders/*/cancel': {'order': running},
    'GET chats': {'data': [{**chats[0], 'order_number': 'DS-10482', 'last_message': 'Sure. I am at the G-9 signal, about 5 minutes away.', 'last_message_at': ago(3)}, {**chats[1], 'order_number': 'DS-10482', 'last_message': 'We are packing your order now.', 'last_message_at': ago(14)},
                           {'id': 1, 'kind': 'support', 'title': 'Help & support', 'unread': 0, 'can_write': True, 'notice': None, 'order_number': None, 'last_message': None, 'last_message_at': None}]},
    'GET faqs': {'data': [{'id': 1, 'question': 'How do I pay?', 'answer': 'In cash, when you get your order.'}, {'id': 2, 'question': 'Can I cancel my order?', 'answer': 'Yes, until the shop accepts it. Open the order and tap Cancel order.'}, {'id': 3, 'question': 'Why is a shop too far?', 'answer': 'Each shop chooses how far it delivers. You can still pick up your order there.'}]},
    'PUT account/profile': {'user': user}, 'POST account/avatar': {'user': user}, 'DELETE account/avatar': {'user': user},
    'GET support': {'conversation': {'id': 1, 'title': 'Support team'}},
    'GET chats/*/messages': {'messages': [message(1, 'Assalam o alaikum! I have picked up your order.', False, 6), message(2, 'Great, thank you. Please ring the bell twice.', True, 5), message(3, 'Sure. I am at the G-9 signal, about 5 minutes away.', False, 3)], 'has_older': False, 'title': 'Hassaan Awan', 'notice': None},
    'GET notifications': {'data': [{'id': 2, 'title': 'Your order is on the way', 'body': 'Hassaan picked up order DS-10482.', 'type': 'order', 'order_number': 'DS-10482', 'is_read': False, 'created_at': ago(6)}, {'id': 1, 'title': 'Welcome to Delicacia Sphere', 'body': 'Use WELCOME10 for 10% off your first order.', 'type': None, 'order_number': None, 'is_read': True, 'created_at': ago(5000)}]},
    'GET unread-counts': {'notifications': 1, 'chats': 2},
}
text = json.dumps(answers, ensure_ascii=False, separators=(',', ':'))
target = ROOT / 'android/app/src/test/resources/demo.json'
target.parent.mkdir(parents=True, exist_ok=True)
target.write_text(text)
assert '"""#' not in text
(ROOT / 'DelicaciaSphere/Customer/Core/DemoAnswers.swift').write_text(f'// Written by demo/build.py.\n#if DEBUG\nlet demoAnswers = #"""\n{text}\n"""#\n#endif\n')
print(len(answers), 'answers,', len(text) // 1000, 'KB')
